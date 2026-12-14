package com.placemarche.dao.memoire;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.CatalogueDao;
import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.LivraisonDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.PaiementDao;
import com.placemarche.dao.PanierDao;
import com.placemarche.dao.TransactionRunner;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.modele.Adresse;
import com.placemarche.modele.Avis;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.Commande;
import com.placemarche.modele.EtatProduit;
import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.PanierItem;
import com.placemarche.modele.Produit;
import com.placemarche.modele.RechercheFacettes;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutExpedition;
import com.placemarche.modele.StatutPaiement;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.Utilisateur;
import com.placemarche.util.PasswordHasher;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Dépôt en mémoire utilisé par les tests JUnit 5 et le mode démonstration hors-ligne.
 */
public class InMemoryRepositories {
    private final AtomicLong seqUser = new AtomicLong(1);
    private final AtomicLong seqAdresse = new AtomicLong(1);
    private final AtomicLong seqBoutique = new AtomicLong(1);
    private final AtomicLong seqCat = new AtomicLong(1);
    private final AtomicLong seqProd = new AtomicLong(1);
    private final AtomicLong seqOffre = new AtomicLong(1);
    private final AtomicLong seqMvt = new AtomicLong(1);
    private final AtomicLong seqCmd = new AtomicLong(1);
    private final AtomicLong seqSc = new AtomicLong(1);
    private final AtomicLong seqLc = new AtomicLong(1);
    private final AtomicLong seqPaiement = new AtomicLong(1);
    private final AtomicLong seqExp = new AtomicLong(1);
    private final AtomicLong seqEvt = new AtomicLong(1);
    private final AtomicLong seqAvis = new AtomicLong(1);

    private final Map<Long, Utilisateur> utilisateurs = new ConcurrentHashMap<>();
    private final Map<Long, Adresse> adresses = new ConcurrentHashMap<>();
    private final Map<Long, Boutique> boutiques = new ConcurrentHashMap<>();
    private final Map<Long, Categorie> categories = new ConcurrentHashMap<>();
    private final Map<Long, Produit> produits = new ConcurrentHashMap<>();
    private final Map<Long, Offre> offres = new ConcurrentHashMap<>();
    private final List<MouvementStock> mouvements = new ArrayList<>();
    private final Map<Long, Commande> commandes = new ConcurrentHashMap<>();
    private final Map<Long, Paiement> paiements = new ConcurrentHashMap<>();
    private final Map<Long, Expedition> expeditions = new ConcurrentHashMap<>();
    private final Map<Long, Avis> avisMap = new ConcurrentHashMap<>();
    private final Map<String, PanierItem> panierItems = new ConcurrentHashMap<>();

    public final TransactionRunner txRunner = new TransactionRunner() {
        @Override
        public <T> T executer(TransactionCallback<T> action) {
            try {
                return action.executer(null);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    };

    public final UtilisateurDao utilisateurDao = new UtilisateurDao() {
        @Override
        public Utilisateur creer(Utilisateur u) {
            u.setId(seqUser.getAndIncrement());
            utilisateurs.put(u.getId(), u);
            return u;
        }

        @Override
        public Optional<Utilisateur> trouverParEmail(String email) {
            return utilisateurs.values().stream()
                    .filter(u -> u.getEmail().equalsIgnoreCase(email))
                    .findFirst();
        }

        @Override
        public Optional<Utilisateur> trouverParId(Long id) {
            return Optional.ofNullable(utilisateurs.get(id));
        }

        @Override
        public List<Adresse> listerAdresses(Long utilisateurId) {
            return adresses.values().stream()
                    .filter(a -> a.getUtilisateurId().equals(utilisateurId))
                    .toList();
        }

        @Override
        public Adresse creerAdresse(Adresse a) {
            a.setId(seqAdresse.getAndIncrement());
            adresses.put(a.getId(), a);
            return a;
        }
    };

    public final BoutiqueDao boutiqueDao = new BoutiqueDao() {
        @Override
        public Boutique creer(Boutique b) {
            b.setId(seqBoutique.getAndIncrement());
            boutiques.put(b.getId(), b);
            return b;
        }

        @Override
        public Optional<Boutique> trouverParId(Long id) {
            return Optional.ofNullable(boutiques.get(id));
        }

        @Override
        public Optional<Boutique> trouverParVendeurId(Long vendeurId) {
            return boutiques.values().stream()
                    .filter(b -> b.getVendeurId().equals(vendeurId))
                    .findFirst();
        }

        @Override
        public List<Boutique> listerToutes(int limite, int offset) {
            return boutiques.values().stream()
                    .skip(Math.max(0, offset))
                    .limit(Math.min(50, Math.max(1, limite)))
                    .toList();
        }

        @Override
        public void mettreAJourStatut(Connection conn, Long boutiqueId, StatutBoutique statut) {
            Boutique b = boutiques.get(boutiqueId);
            if (b != null) {
                b.setStatut(statut);
            }
        }
    };

    public final CatalogueDao catalogueDao = new CatalogueDao() {
        @Override
        public List<Categorie> listerCategories() {
            return new ArrayList<>(categories.values());
        }

        @Override
        public Categorie creerCategorie(Categorie c) {
            c.setId(seqCat.getAndIncrement());
            categories.put(c.getId(), c);
            return c;
        }

        @Override
        public Optional<Categorie> trouverCategorieParId(Long id) {
            return Optional.ofNullable(categories.get(id));
        }

        @Override
        public Produit creerProduit(Produit p) {
            p.setId(seqProd.getAndIncrement());
            Categorie cat = categories.get(p.getCategorieId());
            if (cat != null) {
                p.setCategorieNom(cat.getNom());
            }
            produits.put(p.getId(), p);
            return p;
        }

        @Override
        public Optional<Produit> trouverProduitParId(Long id) {
            return Optional.ofNullable(produits.get(id));
        }

        @Override
        public List<Produit> listerProduits(String motCle, Long categorieId, int limite, int offset) {
            return produits.values().stream()
                    .filter(p -> categorieId == null || p.getCategorieId().equals(categorieId))
                    .filter(p -> motCle == null || motCle.isBlank()
                            || p.getNom().toLowerCase().contains(motCle.toLowerCase())
                            || p.getMarque().toLowerCase().contains(motCle.toLowerCase()))
                    .skip(Math.max(0, offset))
                    .limit(Math.min(50, Math.max(1, limite)))
                    .toList();
        }
    };

    public final OffreDao offreDao = new OffreDao() {
        @Override
        public Offre creer(Offre o) {
            o.setId(seqOffre.getAndIncrement());
            Produit p = produits.get(o.getProduitId());
            Boutique b = boutiques.get(o.getBoutiqueId());
            if (p != null) {
                o.setCategorieId(p.getCategorieId());
                o.setCategorieNom(p.getCategorieNom());
                o.setNomProduit(p.getNom());
                o.setMarqueProduit(p.getMarque());
            }
            if (b != null) {
                o.setNomBoutique(b.getNom());
            }
            offres.put(o.getId(), o);
            return o;
        }

        @Override
        public Optional<Offre> trouverParId(Long id) {
            Offre o = offres.get(id);
            if (o != null) {
                majNoteMoyenne(o);
            }
            return Optional.ofNullable(o);
        }

        @Override
        public Optional<Offre> trouverParBoutiqueProduitEtat(Long boutiqueId, Long produitId, EtatProduit etat) {
            return offres.values().stream()
                    .filter(o -> o.getBoutiqueId().equals(boutiqueId)
                            && o.getProduitId().equals(produitId)
                            && o.getEtat() == etat)
                    .findFirst();
        }

        @Override
        public List<Offre> listerOffresActives(String recherche, Long categorieId, int limite, int offset) {
            RechercheFacettes.Critere c = new RechercheFacettes.Critere();
            c.setMotCle(recherche);
            c.setCategorieId(categorieId);
            c.setTaillePage(limite);
            c.setPage(Math.max(0, offset / Math.max(1, limite)));
            c.setTri(RechercheFacettes.Tri.PRIX_CROISSANT);
            return rechercherAvecFacettes(c).getOffres();
        }

        @Override
        public RechercheFacettes.Resultat rechercherAvecFacettes(RechercheFacettes.Critere c) {
            List<Offre> filtrees = offres.values().stream()
                    .peek(this::majNoteMoyenne)
                    .filter(Offre::isActive)
                    .filter(o -> {
                        Boutique b = boutiques.get(o.getBoutiqueId());
                        return b != null && b.getStatut() == StatutBoutique.VALIDEE;
                    })
                    .filter(o -> {
                        Produit p = produits.get(o.getProduitId());
                        if (p == null) return false;
                        if (c.getMotCle() != null && !c.getMotCle().isBlank()) {
                            String m = c.getMotCle().toLowerCase();
                            boolean match = p.getNom().toLowerCase().contains(m)
                                    || (p.getDescription() != null && p.getDescription().toLowerCase().contains(m))
                                    || (p.getMarque() != null && p.getMarque().toLowerCase().contains(m));
                            if (!match) return false;
                        }
                        if (c.getCategorieId() != null && !p.getCategorieId().equals(c.getCategorieId())) return false;
                        if (c.getPrixMin() != null && o.getPrix().compareTo(c.getPrixMin()) < 0) return false;
                        if (c.getPrixMax() != null && o.getPrix().compareTo(c.getPrixMax()) > 0) return false;
                        if (c.getBoutiqueId() != null && !o.getBoutiqueId().equals(c.getBoutiqueId())) return false;
                        if (c.getMarque() != null && !c.getMarque().isBlank() && !c.getMarque().equalsIgnoreCase(p.getMarque())) return false;
                        if (c.getEtat() != null && o.getEtat() != c.getEtat()) return false;
                        if (c.getAttributFiltre() != null && !c.getAttributFiltre().isBlank()) {
                            String attr = p.getAttributsJson() == null ? "" : p.getAttributsJson().toLowerCase();
                            if (!attr.contains(c.getAttributFiltre().toLowerCase())) return false;
                        }
                        if (c.isUniquementDisponibles() && o.getStockDisponible() <= 0) return false;
                        if (c.getNoteMinimale() != null && c.getNoteMinimale() > 0 && o.getNoteMoyenne() < c.getNoteMinimale()) return false;
                        return true;
                    })
                    .toList();

            Comparator<Offre> comp = switch (c.getTri()) {
                case PRIX_CROISSANT -> Comparator.comparing(Offre::getPrix);
                case PRIX_DECROISSANT -> Comparator.comparing(Offre::getPrix).reversed();
                case NOUVEAUTE -> Comparator.comparing(Offre::getDateCreation).reversed();
                case PERTINENCE -> Comparator.comparingInt(Offre::getStockDisponible).reversed().thenComparing(Offre::getPrix);
            };

            List<Offre> pageOffres = filtrees.stream()
                    .sorted(comp)
                    .skip((long) c.getPage() * c.getTaillePage())
                    .limit(c.getTaillePage())
                    .toList();

            RechercheFacettes.Resultat res = new RechercheFacettes.Resultat();
            res.setOffres(pageOffres);
            res.setTotalResultats(filtrees.size());
            res.setFacetteCategories(filtrees.stream().collect(Collectors.groupingBy(
                    o -> o.getCategorieNom() != null ? o.getCategorieNom() : "Autre", LinkedHashMap::new, Collectors.counting())));
            res.setFacetteMarques(filtrees.stream().collect(Collectors.groupingBy(
                    o -> o.getMarqueProduit() != null && !o.getMarqueProduit().isBlank() ? o.getMarqueProduit() : "Sans marque",
                    LinkedHashMap::new, Collectors.counting())));
            res.setFacetteBoutiques(filtrees.stream().collect(Collectors.groupingBy(
                    o -> o.getNomBoutique() != null ? o.getNomBoutique() : "Boutique", LinkedHashMap::new, Collectors.counting())));
            res.setFacetteEtats(filtrees.stream().collect(Collectors.groupingBy(
                    o -> o.getEtat().name(), LinkedHashMap::new, Collectors.counting())));
            return res;
        }

        private void majNoteMoyenne(Offre o) {
            double avg = avisMap.values().stream()
                    .filter(a -> a.getOffreId().equals(o.getId()))
                    .mapToInt(Avis::getNote)
                    .average()
                    .orElse(0.0);
            o.setNoteMoyenne(avg);
        }

        @Override
        public List<Offre> listerOffresParCurseur(Long dernierId, int limite) {
            long curseur = dernierId == null ? 0L : dernierId;
            return offres.values().stream()
                    .filter(Offre::isActive)
                    .filter(o -> o.getId() > curseur)
                    .sorted(Comparator.comparing(Offre::getId))
                    .limit(Math.min(50, Math.max(1, limite)))
                    .toList();
        }

        @Override
        public List<Offre> listerParBoutique(Long boutiqueId, int limite, int offset) {
            return offres.values().stream()
                    .filter(o -> o.getBoutiqueId().equals(boutiqueId))
                    .skip(Math.max(0, offset))
                    .limit(Math.min(50, Math.max(1, limite)))
                    .toList();
        }

        @Override
        public void desactiverOffresBoutique(Connection conn, Long boutiqueId) {
            offres.values().stream()
                    .filter(o -> o.getBoutiqueId().equals(boutiqueId))
                    .forEach(o -> o.setActive(false));
        }

        @Override
        public void mettreAJourActive(Long offreId, boolean active) {
            Offre o = offres.get(offreId);
            if (o != null) o.setActive(active);
        }

        @Override
        public void ajusterStockPhysique(Connection conn, Long offreId, int deltaPhysique) {
            Offre o = offres.get(offreId);
            if (o != null) {
                synchronized (o) {
                    o.setStockPhysique(o.getStockPhysique() + deltaPhysique);
                    o.setVersion(o.getVersion() + 1);
                }
            }
        }

        @Override
        public boolean reserverStockOptimiste(Connection conn, Long offreId, int quantite, int versionAttendue) {
            Offre o = offres.get(offreId);
            if (o == null) return false;
            synchronized (o) {
                if (!o.isActive() || o.getVersion() != versionAttendue || o.getStockDisponible() < quantite) {
                    return false;
                }
                o.reserverStock(quantite);
                o.setVersion(o.getVersion() + 1);
                return true;
            }
        }

        @Override
        public void decrementerStockDefinitif(Connection conn, Long offreId, int quantite) {
            Offre o = offres.get(offreId);
            if (o != null) {
                synchronized (o) {
                    o.decrementerStockDefinitif(quantite);
                    o.setVersion(o.getVersion() + 1);
                }
            }
        }

        @Override
        public void libererStockReserve(Connection conn, Long offreId, int quantite) {
            Offre o = offres.get(offreId);
            if (o != null) {
                synchronized (o) {
                    o.libererStock(quantite);
                    o.setVersion(o.getVersion() + 1);
                }
            }
        }

        @Override
        public void enregistrerMouvement(Connection conn, MouvementStock m) {
            m.setId(seqMvt.getAndIncrement());
            synchronized (mouvements) {
                mouvements.add(m);
            }
        }

        @Override
        public List<MouvementStock> listerMouvements(Long offreId, int limite, int offset) {
            synchronized (mouvements) {
                return mouvements.stream()
                        .filter(m -> m.getOffreId().equals(offreId))
                        .sorted(Comparator.comparing(MouvementStock::getDateMouvement).reversed())
                        .skip(Math.max(0, offset))
                        .limit(Math.min(50, Math.max(1, limite)))
                        .toList();
            }
        }
    };

    public final CommandeDao commandeDao = new CommandeDao() {
        @Override
        public Commande sauvegarderCommande(Connection conn, Commande commande) {
            commande.setId(seqCmd.getAndIncrement());
            for (SousCommande sc : commande.getSousCommandes()) {
                sc.setId(seqSc.getAndIncrement());
                sc.setCommandeId(commande.getId());
                for (LigneCommande lc : sc.getLignes()) {
                    lc.setId(seqLc.getAndIncrement());
                    lc.setSousCommandeId(sc.getId());
                }
            }
            commandes.put(commande.getId(), commande);
            return commande;
        }

        @Override
        public Optional<Commande> trouverCommandeParId(Long id) {
            return Optional.ofNullable(commandes.get(id));
        }

        @Override
        public Optional<SousCommande> trouverSousCommandeParId(Long id) {
            return commandes.values().stream()
                    .flatMap(c -> c.getSousCommandes().stream())
                    .filter(sc -> sc.getId().equals(id))
                    .findFirst();
        }

        @Override
        public void mettreAJourStatutCommande(Connection conn, Long commandeId, StatutCommande statut) {
            Commande c = commandes.get(commandeId);
            if (c != null) c.setStatut(statut);
        }

        @Override
        public void mettreAJourStatutSousCommande(Connection conn, Long sousCommandeId, StatutSousCommande statut) {
            trouverSousCommandeParId(sousCommandeId).ifPresent(sc -> sc.setStatut(statut));
        }

        @Override
        public List<Commande> listerCommandesExpirables(LocalDateTime maintenant) {
            return commandes.values().stream()
                    .filter(c -> c.estExpirable(maintenant))
                    .toList();
        }

        @Override
        public List<Commande> listerParClient(Long clientId, int limite, int offset) {
            return commandes.values().stream()
                    .filter(c -> c.getClientId().equals(clientId))
                    .sorted(Comparator.comparing(Commande::getDateCreation).reversed())
                    .skip(Math.max(0, offset))
                    .limit(Math.min(50, Math.max(1, limite)))
                    .toList();
        }

        @Override
        public List<SousCommande> listerSousCommandesParBoutique(Long boutiqueId, int limite, int offset) {
            return commandes.values().stream()
                    .flatMap(c -> c.getSousCommandes().stream())
                    .filter(sc -> sc.getBoutiqueId().equals(boutiqueId))
                    .sorted(Comparator.comparing(SousCommande::getDateCreation).reversed())
                    .skip(Math.max(0, offset))
                    .limit(Math.min(50, Math.max(1, limite)))
                    .toList();
        }

        @Override
        public List<SousCommande> listerSousCommandesPayeesParBoutique(Long boutiqueId, LocalDateTime debut, LocalDateTime fin) {
            return commandes.values().stream()
                    .flatMap(c -> c.getSousCommandes().stream())
                    .filter(sc -> sc.getBoutiqueId().equals(boutiqueId))
                    .filter(sc -> sc.getStatut() == StatutSousCommande.PAYEE
                            || sc.getStatut() == StatutSousCommande.EN_PREPARATION
                            || sc.getStatut() == StatutSousCommande.EXPEDIEE
                            || sc.getStatut() == StatutSousCommande.LIVREE)
                    .filter(sc -> !sc.getDateCreation().isBefore(debut) && !sc.getDateCreation().isAfter(fin))
                    .toList();
        }

        @Override
        public List<SousCommande> listerToutesSousCommandes(int limite, int offset) {
            return commandes.values().stream()
                    .flatMap(c -> c.getSousCommandes().stream())
                    .sorted(Comparator.comparing(SousCommande::getDateCreation).reversed())
                    .skip(Math.max(0, offset))
                    .limit(Math.min(50, Math.max(1, limite)))
                    .toList();
        }
    };

    public final PaiementDao paiementDao = new PaiementDao() {
        @Override
        public Paiement enregistrer(Connection conn, Paiement p) {
            p.setId(seqPaiement.getAndIncrement());
            paiements.put(p.getId(), p);
            return p;
        }

        @Override
        public Optional<Paiement> trouverParReferenceTransaction(String referenceTransaction) {
            return paiements.values().stream()
                    .filter(p -> p.getReferenceTransaction().equals(referenceTransaction))
                    .findFirst();
        }

        @Override
        public Optional<Paiement> trouverParCommandeId(Long commandeId) {
            return paiements.values().stream()
                    .filter(p -> p.getCommandeId().equals(commandeId))
                    .findFirst();
        }

        @Override
        public void mettreAJourStatut(Connection conn, Long paiementId, StatutPaiement statut) {
            Paiement p = paiements.get(paiementId);
            if (p != null) p.setStatut(statut);
        }
    };

    public final LivraisonDao livraisonDao = new LivraisonDao() {
        @Override
        public Expedition creerExpedition(Connection conn, Expedition e) {
            e.setId(seqExp.getAndIncrement());
            expeditions.put(e.getId(), e);
            return e;
        }

        @Override
        public void ajouterEvenement(Connection conn, EvenementSuivi evt) {
            evt.setId(seqEvt.getAndIncrement());
            Expedition e = expeditions.get(evt.getExpeditionId());
            if (e != null) {
                e.getEvenements().add(evt);
            }
        }

        @Override
        public void mettreAJourStatutExpedition(Connection conn, Long expeditionId, StatutExpedition statut) {
            Expedition e = expeditions.get(expeditionId);
            if (e != null) e.setStatutActuel(statut);
        }

        @Override
        public Optional<Expedition> trouverExpeditionParSousCommande(Long sousCommandeId) {
            return expeditions.values().stream()
                    .filter(e -> e.getSousCommandeId().equals(sousCommandeId))
                    .findFirst();
        }

        @Override
        public Avis creerAvis(Avis avis) {
            avis.setId(seqAvis.getAndIncrement());
            avisMap.put(avis.getId(), avis);
            return avis;
        }

        @Override
        public boolean existeAvisPourLigne(Long ligneCommandeId) {
            return avisMap.values().stream()
                    .anyMatch(a -> a.getLigneCommandeId().equals(ligneCommandeId));
        }

        @Override
        public List<Avis> listerAvisOffre(Long offreId, int limite, int offset) {
            return avisMap.values().stream()
                    .filter(a -> a.getOffreId().equals(offreId))
                    .sorted(Comparator.comparing(Avis::getDateAvis).reversed())
                    .skip(Math.max(0, offset))
                    .limit(Math.min(50, Math.max(1, limite)))
                    .toList();
        }
    };

    public final PanierDao panierDao = new PanierDao() {
        @Override
        public List<PanierItem> listerParClient(Long clientId) {
            return panierItems.values().stream()
                    .filter(i -> i.getClientId().equals(clientId))
                    .toList();
        }

        @Override
        public void sauvegarderOuMettreAJour(Long clientId, Long offreId, int quantite) {
            panierItems.put(clientId + ":" + offreId, new PanierItem(clientId, offreId, quantite));
        }

        @Override
        public void supprimerLigne(Long clientId, Long offreId) {
            panierItems.remove(clientId + ":" + offreId);
        }

        @Override
        public void vider(Connection conn, Long clientId) {
            panierItems.keySet().removeIf(k -> k.startsWith(clientId + ":"));
        }
    };

    public void peuplerDonneesDemo() {
        utilisateurDao.creer(new Utilisateur(null, "Administrateur ISEP", "admin@placemarche.sn",
                PasswordHasher.hash("Passer123!"), "770000001", Role.ADMIN));
        Utilisateur client = utilisateurDao.creer(new Utilisateur(null, "Awa Diop", "client@placemarche.sn",
                PasswordHasher.hash("Passer123!"), "770000002", Role.CLIENT));
        utilisateurDao.creerAdresse(new Adresse(null, client.getId(), "Domicile", "Cité Keur Gorgui, Lot 14", "Dakar", "Sénégal", true));

        Utilisateur v1 = utilisateurDao.creer(new Utilisateur(null, "Moussa Ndiaye", "vendeur1@placemarche.sn",
                PasswordHasher.hash("Passer123!"), "770000003", Role.VENDEUR));
        Utilisateur v2 = utilisateurDao.creer(new Utilisateur(null, "Fatou Sarr", "vendeur2@placemarche.sn",
                PasswordHasher.hash("Passer123!"), "770000004", Role.VENDEUR));

        Boutique b1 = new Boutique();
        b1.setVendeurId(v1.getId());
        b1.setNom("Dakar Tech Store");
        b1.setDescription("Matériel informatique et accessoires");
        b1.setCoordonneesReversement("OM-770000003");
        b1.setTauxCommission(new BigDecimal("0.08"));
        b1.setStatut(StatutBoutique.VALIDEE);
        boutiqueDao.creer(b1);

        Boutique b2 = new Boutique();
        b2.setVendeurId(v2.getId());
        b2.setNom("Artisanat Teranga");
        b2.setDescription("Mode locale et accessoires artisanaux");
        b2.setCoordonneesReversement("WAVE-770000004");
        b2.setStatut(StatutBoutique.VALIDEE);
        boutiqueDao.creer(b2);

        Categorie catInfo = catalogueDao.creerCategorie(new Categorie(null, null, "Informatique", new BigDecimal("0.09")));
        Categorie catMode = catalogueDao.creerCategorie(new Categorie(null, null, "Mode & Artisanat", new BigDecimal("0.12")));

        Produit p1 = new Produit();
        p1.setCategorieId(catInfo.getId());
        p1.setNom("Ordinateur Portable Pro 15\"");
        p1.setDescription("16 Go RAM, SSD 512 Go, écran Full HD");
        p1.setMarque("Lenovo");
        p1.setAttributsJson("{\"couleur\":\"Gris\",\"taille\":\"15 pouces\"}");
        catalogueDao.creerProduit(p1);

        Produit p2 = new Produit();
        p2.setCategorieId(catInfo.getId());
        p2.setNom("Casque Sans Fil ANC");
        p2.setDescription("Réduction active de bruit, autonomie 30h");
        p2.setMarque("Sony");
        p2.setAttributsJson("{\"couleur\":\"Noir\"}");
        catalogueDao.creerProduit(p2);

        Produit p3 = new Produit();
        p3.setCategorieId(catMode.getId());
        p3.setNom("Sac en cuir tressé");
        p3.setDescription("Fait main par des artisans locaux");
        p3.setMarque("Teranga");
        p3.setAttributsJson("{\"couleur\":\"Marron\",\"matiere\":\"Cuir\"}");
        catalogueDao.creerProduit(p3);

        Offre o1 = new Offre();
        o1.setProduitId(p1.getId());
        o1.setBoutiqueId(b1.getId());
        o1.setPrix(new BigDecimal("385000"));
        o1.setEtat(EtatProduit.NEUF);
        o1.setStockPhysique(8);
        offreDao.creer(o1);

        Offre o2 = new Offre();
        o2.setProduitId(p2.getId());
        o2.setBoutiqueId(b1.getId());
        o2.setPrix(new BigDecimal("65000"));
        o2.setEtat(EtatProduit.NEUF);
        o2.setStockPhysique(15);
        offreDao.creer(o2);

        Offre o3 = new Offre();
        o3.setProduitId(p3.getId());
        o3.setBoutiqueId(b2.getId());
        o3.setPrix(new BigDecimal("24500"));
        o3.setEtat(EtatProduit.NEUF);
        o3.setStockPhysique(10);
        offreDao.creer(o3);
    }
}
