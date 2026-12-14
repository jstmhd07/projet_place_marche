package com.placemarche.service;

import com.placemarche.dao.CatalogueDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.TransactionRunner;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.EtatProduit;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Produit;
import com.placemarche.modele.RechercheFacettes;
import com.placemarche.modele.Role;
import com.placemarche.modele.TypeMouvementStock;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.exception.AccesRefuseException;
import com.placemarche.service.exception.MetierException;
import com.placemarche.util.CacheTTL;
import com.placemarche.util.JournalLogger;

import java.math.BigDecimal;
import java.util.List;

/**
 * Gestion du catalogue, recherche à facettes avec cache TTL, offres vendeurs et stocks.
 * Couvre EF-05..EF-15, RG-01, RG-02, RG-03, RG-15.
 */
public class CatalogueService {
    private final CatalogueDao catalogueDao;
    private final OffreDao offreDao;
    private final BoutiqueService boutiqueService;
    private final TransactionRunner txRunner;
    private final AuthService authService;

    private final CacheTTL<String, List<Categorie>> cacheCategories = new CacheTTL<>(60_000);
    private final CacheTTL<Long, Produit> cacheProduits = new CacheTTL<>(30_000);
    private final CacheTTL<String, RechercheFacettes.Resultat> cacheFacettes = new CacheTTL<>(15_000);

    public CatalogueService(CatalogueDao catalogueDao, OffreDao offreDao,
                            BoutiqueService boutiqueService, TransactionRunner txRunner, AuthService authService) {
        this.catalogueDao = catalogueDao;
        this.offreDao = offreDao;
        this.boutiqueService = boutiqueService;
        this.txRunner = txRunner;
        this.authService = authService;
    }

    public List<Categorie> listerCategories() {
        return cacheCategories.obtenirOuCalculer("TOUTES", catalogueDao::listerCategories);
    }

    public Categorie creerCategorie(Long parentId, String nom, BigDecimal tauxCommission) {
        authService.exigerRole(Role.ADMIN);
        if (nom == null || nom.isBlank()) {
            throw new MetierException("Le nom de catégorie est obligatoire.");
        }
        Categorie c = catalogueDao.creerCategorie(new Categorie(null, parentId, nom.trim(), tauxCommission));
        cacheCategories.invaliderTout();
        cacheFacettes.invaliderTout();
        return c;
    }

    public Produit creerProduit(Long categorieId, String nom, String description, String marque) {
        return creerProduit(categorieId, nom, description, marque, null);
    }

    public Produit creerProduit(Long categorieId, String nom, String description, String marque, String attributsJson) {
        authService.exigerConnecte();
        if (nom == null || nom.isBlank() || categorieId == null) {
            throw new MetierException("Catégorie et nom du produit sont obligatoires.");
        }
        catalogueDao.trouverCategorieParId(categorieId)
                .orElseThrow(() -> new MetierException("Catégorie introuvable."));
        Produit p = new Produit();
        p.setCategorieId(categorieId);
        p.setNom(nom.trim());
        p.setDescription(description != null ? description.trim() : "");
        p.setMarque(marque != null ? marque.trim() : "");
        p.setAttributsJson(attributsJson);
        Produit cree = catalogueDao.creerProduit(p);
        cacheProduits.invaliderTout();
        cacheFacettes.invaliderTout();
        return cree;
    }

    public Produit trouverProduit(Long produitId) {
        return cacheProduits.obtenirOuCalculer(produitId, () ->
                catalogueDao.trouverProduitParId(produitId)
                        .orElseThrow(() -> new MetierException("Produit introuvable : " + produitId)));
    }

    public List<Produit> listerProduits(String motCle, Long categorieId, int limite, int offset) {
        return catalogueDao.listerProduits(motCle, categorieId, limite, offset);
    }

    public List<Offre> rechercherOffresActives(String motCle, Long categorieId, int limite, int offset) {
        return offreDao.listerOffresActives(motCle, categorieId, limite, offset);
    }

    public RechercheFacettes.Resultat rechercherAvecFacettes(RechercheFacettes.Critere critere) {
        String cle = (critere.getMotCle() == null ? "" : critere.getMotCle()) + "|" +
                     critere.getCategorieId() + "|" + critere.getPrixMin() + "|" + critere.getPrixMax() + "|" +
                     critere.getBoutiqueId() + "|" + critere.getMarque() + "|" + critere.getEtat() + "|" +
                     critere.getAttributFiltre() + "|" + critere.isUniquementDisponibles() + "|" +
                     critere.getNoteMinimale() + "|" + critere.getTri() + "|" + critere.getPage() + "|" + critere.getTaillePage();
        return cacheFacettes.obtenirOuCalculer(cle, () -> offreDao.rechercherAvecFacettes(critere));
    }

    public List<Offre> listerOffresParCurseur(Long dernierId, int limite) {
        return offreDao.listerOffresParCurseur(dernierId, limite);
    }

    public List<Offre> listerMesOffres(int limite, int offset) {
        Utilisateur vendeur = authService.exigerRole(Role.VENDEUR);
        Boutique boutique = boutiqueService.trouverMaBoutique()
                .orElseThrow(() -> new MetierException("Aucune boutique trouvée pour ce vendeur."));
        return offreDao.listerParBoutique(boutique.getId(), limite, offset);
    }

    public List<Offre> listerMesOffresSousSeuilAlerte() {
        return listerMesOffres(50, 0).stream()
                .filter(Offre::estSousSeuilAlerte)
                .toList();
    }

    public Offre publierOffre(Long produitId, BigDecimal prix, EtatProduit etat, int stockInitial, int seuilAlerte) {
        Utilisateur vendeur = authService.exigerRole(Role.VENDEUR);
        Boutique boutique = boutiqueService.exigerBoutiqueValideePourVendeur(vendeur.getId());

        if (prix == null || prix.compareTo(BigDecimal.ZERO) <= 0) {
            throw new MetierException("Le prix doit être strictement positif.");
        }
        if (stockInitial < 0) {
            throw new MetierException("Le stock initial ne peut pas être négatif (RG-03).");
        }
        catalogueDao.trouverProduitParId(produitId)
                .orElseThrow(() -> new MetierException("Produit introuvable."));

        EtatProduit etatCible = etat == null ? EtatProduit.NEUF : etat;
        if (offreDao.trouverParBoutiqueProduitEtat(boutique.getId(), produitId, etatCible).isPresent()) {
            throw new MetierException("Une offre existe déjà pour ce produit et cet état dans votre boutique (RG-02).");
        }

        Offre offre = new Offre();
        offre.setProduitId(produitId);
        offre.setBoutiqueId(boutique.getId());
        offre.setPrix(prix);
        offre.setEtat(etatCible);
        offre.setStockPhysique(stockInitial);
        offre.setStockReserve(0);
        offre.setSeuilAlerte(Math.max(0, seuilAlerte));
        offre.setActive(true);

        Offre creee = offreDao.creer(offre);
        if (stockInitial > 0) {
            txRunner.executer(conn -> {
                offreDao.enregistrerMouvement(conn,
                        new MouvementStock(creee.getId(), TypeMouvementStock.ENTREE, stockInitial, "Stock initial"));
                return null;
            });
        }
        invaliderCachesCatalogue();
        return creee;
    }

    /**
     * EF-08 : activation/désactivation d'une offre par son vendeur.
     */
    public void activerOuDesactiverOffre(Long offreId, boolean active) {
        Boutique boutique = exigerBoutiqueVendeurConnecte();
        Offre offre = offreDao.trouverParId(offreId)
                .orElseThrow(() -> new MetierException("Offre introuvable."));
        if (!offre.getBoutiqueId().equals(boutique.getId())) {
            throw new AccesRefuseException("Un vendeur ne peut modifier que ses propres offres (RG-15).");
        }
        if (active && !boutique.estValidee()) {
            throw new MetierException("Impossible d'activer une offre tant que la boutique n'est pas VALIDEE (RG-01).");
        }
        offreDao.mettreAJourActive(offreId, active);
        invaliderCachesCatalogue();
    }

    public void ajusterStock(Long offreId, int delta, String motif) {
        Boutique boutique = exigerBoutiqueVendeurConnecte();
        Offre offre = offreDao.trouverParId(offreId)
                .orElseThrow(() -> new MetierException("Offre introuvable."));
        if (!offre.getBoutiqueId().equals(boutique.getId())) {
            throw new AccesRefuseException("Un vendeur ne peut modifier que ses propres offres (RG-15).");
        }
        if (offre.getStockPhysique() + delta < offre.getStockReserve()) {
            throw new MetierException("Stock disponible insuffisant pour effectuer ce retrait (RG-03).");
        }
        TypeMouvementStock type = delta >= 0 ? TypeMouvementStock.ENTREE : TypeMouvementStock.AJUSTEMENT;
        txRunner.executer(conn -> {
            offreDao.ajusterStockPhysique(conn, offreId, delta);
            offreDao.enregistrerMouvement(conn,
                    new MouvementStock(offreId, type, Math.abs(delta), motif != null ? motif : "Ajustement vendeur"));
            return null;
        });
        int nouveauStock = offre.getStockPhysique() + delta;
        if (nouveauStock <= offre.getSeuilAlerte()) {
            JournalLogger.journaliser("ALERTE_STOCK",
                    "Offre #" + offreId + " (" + offre.getNomProduit() + ") sous le seuil d'alerte : " + nouveauStock);
        }
        invaliderCachesCatalogue();
    }

    public List<MouvementStock> listerMouvementsStock(Long offreId) {
        Boutique boutique = exigerBoutiqueVendeurConnecte();
        Offre offre = offreDao.trouverParId(offreId)
                .orElseThrow(() -> new MetierException("Offre introuvable."));
        if (!offre.getBoutiqueId().equals(boutique.getId())) {
            throw new AccesRefuseException("Accès refusé à l'historique d'une autre boutique (RG-15).");
        }
        return offreDao.listerMouvements(offreId, 50, 0);
    }

    public void invaliderCachesCatalogue() {
        cacheFacettes.invaliderTout();
        cacheProduits.invaliderTout();
    }

    private Boutique exigerBoutiqueVendeurConnecte() {
        authService.exigerRole(Role.VENDEUR);
        return boutiqueService.trouverMaBoutique()
                .orElseThrow(() -> new MetierException("Boutique introuvable."));
    }
}
