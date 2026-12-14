package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.CatalogueDao;
import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.PaiementDao;
import com.placemarche.dao.TransactionRunner;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.Commande;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.PanierItem;
import com.placemarche.modele.Produit;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutPaiement;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.TypeMouvementStock;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.exception.AccesRefuseException;
import com.placemarche.service.exception.ConcurrenceException;
import com.placemarche.service.exception.MetierException;
import com.placemarche.service.exception.StockInsuffisantException;
import com.placemarche.service.externe.PasserellePaiement;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Validation du panier, découpage multi-vendeurs, annulation (RG-11) et expiration (RG-06).
 */
public class CommandeService {
    private static final BigDecimal TAUX_DEFAUT_PLATEFORME = new BigDecimal("0.10");

    private final OffreDao offreDao;
    private final BoutiqueDao boutiqueDao;
    private final CatalogueDao catalogueDao;
    private final CommandeDao commandeDao;
    private final PaiementDao paiementDao;
    private final PasserellePaiement passerelle;
    private final TransactionRunner txRunner;
    private final AuthService authService;

    public CommandeService(OffreDao offreDao, BoutiqueDao boutiqueDao, CatalogueDao catalogueDao,
                           CommandeDao commandeDao, TransactionRunner txRunner, AuthService authService) {
        this(offreDao, boutiqueDao, catalogueDao, commandeDao, null, null, txRunner, authService);
    }

    public CommandeService(OffreDao offreDao, BoutiqueDao boutiqueDao, CatalogueDao catalogueDao,
                           CommandeDao commandeDao, PaiementDao paiementDao, PasserellePaiement passerelle,
                           TransactionRunner txRunner, AuthService authService) {
        this.offreDao = offreDao;
        this.boutiqueDao = boutiqueDao;
        this.catalogueDao = catalogueDao;
        this.commandeDao = commandeDao;
        this.paiementDao = paiementDao;
        this.passerelle = passerelle;
        this.txRunner = txRunner;
        this.authService = authService;
    }

    public BigDecimal determinerTauxCommission(Boutique boutique, Categorie categorie) {
        if (boutique != null && boutique.getTauxCommission() != null) {
            return boutique.getTauxCommission();
        }
        if (categorie != null && categorie.getTauxCommission() != null) {
            return categorie.getTauxCommission();
        }
        return TAUX_DEFAUT_PLATEFORME;
    }

    public Commande passerCommande(Long adresseLivraisonId, List<PanierItem> items) {
        Utilisateur client = authService.exigerRole(Role.CLIENT);
        if (adresseLivraisonId == null) {
            throw new MetierException("Une adresse de livraison est obligatoire.");
        }
        if (items == null || items.isEmpty()) {
            throw new MetierException("Le panier est vide.");
        }

        return txRunner.executer(conn -> {
            String refCommande = "CMD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            Commande commande = new Commande();
            commande.setClientId(client.getId());
            commande.setAdresseLivraisonId(adresseLivraisonId);
            commande.setReference(refCommande);
            commande.setStatut(StatutCommande.EN_ATTENTE);
            LocalDateTime maintenant = LocalDateTime.now();
            commande.setDateCreation(maintenant);
            commande.setDateExpiration(maintenant.plusMinutes(15));

            Map<Long, SousCommande> parBoutique = new LinkedHashMap<>();
            int indexSc = 1;

            for (PanierItem item : items) {
                if (item.getQuantite() <= 0) {
                    throw new MetierException("La quantité doit être supérieure à zéro.");
                }
                Offre offre = offreDao.trouverParId(item.getOffreId())
                        .orElseThrow(() -> new MetierException("Offre introuvable : " + item.getOffreId()));

                Boutique boutique = boutiqueDao.trouverParId(offre.getBoutiqueId())
                        .orElseThrow(() -> new MetierException("Boutique introuvable."));

                if (!offre.isActive() || boutique.getStatut() != StatutBoutique.VALIDEE) {
                    throw new MetierException("L'offre '" + offre.getNomProduit() + "' n'est plus disponible (RG-01).");
                }
                if (offre.getStockDisponible() < item.getQuantite()) {
                    throw new StockInsuffisantException(
                            "Stock insuffisant pour '" + offre.getNomProduit() + "' (disponible : " + offre.getStockDisponible() + ").");
                }

                boolean reserve = offreDao.reserverStockOptimiste(conn, offre.getId(), item.getQuantite(), offre.getVersion());
                if (!reserve) {
                    throw new ConcurrenceException(
                            "Conflit de stock concurrent sur '" + offre.getNomProduit() + "'. Veuillez réessayer.");
                }

                offreDao.enregistrerMouvement(conn, new MouvementStock(
                        offre.getId(), TypeMouvementStock.RESERVATION, item.getQuantite(),
                        "Réservation commande " + refCommande));

                Produit produit = catalogueDao.trouverProduitParId(offre.getProduitId())
                        .orElseThrow(() -> new MetierException("Produit introuvable."));
                Categorie categorie = catalogueDao.trouverCategorieParId(produit.getCategorieId()).orElse(null);

                BigDecimal taux = determinerTauxCommission(boutique, categorie);
                LigneCommande ligne = new LigneCommande(offre.getId(), item.getQuantite(), offre.getPrix(), taux);

                SousCommande sc = parBoutique.get(boutique.getId());
                if (sc == null) {
                    sc = new SousCommande();
                    sc.setBoutiqueId(boutique.getId());
                    sc.setNumero(refCommande + "-V" + indexSc++);
                    sc.setStatut(StatutSousCommande.EN_ATTENTE);
                    parBoutique.put(boutique.getId(), sc);
                }
                sc.getLignes().add(ligne);
            }

            for (SousCommande sc : parBoutique.values()) {
                sc.recalculerTotaux();
                commande.getSousCommandes().add(sc);
            }
            commande.calculerTotal();

            return commandeDao.sauvegarderCommande(conn, commande);
        });
    }

    /**
     * EF-19, EF-24, RG-11 : annulation par le client tant qu'aucune sous-commande n'est EXPEDIEE ou LIVREE.
     */
    public void annulerCommande(Long commandeId) {
        Utilisateur client = authService.exigerRole(Role.CLIENT);
        Commande cmd = commandeDao.trouverCommandeParId(commandeId)
                .orElseThrow(() -> new MetierException("Commande introuvable."));
        if (!cmd.getClientId().equals(client.getId())) {
            throw new AccesRefuseException("Vous ne pouvez annuler que vos propres commandes.");
        }
        if (!cmd.peutEtreAnnulee()) {
            throw new MetierException("Annulation impossible : au moins une sous-commande est déjà expédiée ou livrée (RG-11).");
        }

        boolean etaitPayee = cmd.getStatut() == StatutCommande.PAYEE || cmd.getStatut() == StatutCommande.EN_PREPARATION;

        txRunner.executer(conn -> {
            for (SousCommande sc : cmd.getSousCommandes()) {
                commandeDao.mettreAJourStatutSousCommande(conn, sc.getId(), StatutSousCommande.ANNULEE);
                for (LigneCommande lc : sc.getLignes()) {
                    if (etaitPayee) {
                        offreDao.ajusterStockPhysique(conn, lc.getOffreId(), lc.getQuantite());
                        offreDao.enregistrerMouvement(conn, new MouvementStock(
                                lc.getOffreId(), TypeMouvementStock.ENTREE, lc.getQuantite(),
                                "Retour stock suite à annulation " + cmd.getReference()));
                    } else {
                        offreDao.libererStockReserve(conn, lc.getOffreId(), lc.getQuantite());
                        offreDao.enregistrerMouvement(conn, new MouvementStock(
                                lc.getOffreId(), TypeMouvementStock.LIBERATION, lc.getQuantite(),
                                "Libération réservation suite à annulation " + cmd.getReference()));
                    }
                }
            }
            commandeDao.mettreAJourStatutCommande(conn, cmd.getId(), StatutCommande.ANNULEE);

            if (etaitPayee && paiementDao != null && passerelle != null) {
                Optional<Paiement> pOpt = paiementDao.trouverParCommandeId(cmd.getId());
                if (pOpt.isPresent() && pOpt.get().getStatut() == StatutPaiement.SUCCES) {
                    passerelle.rembourser(pOpt.get().getReferenceTransaction(), cmd.getMontantTotal());
                    paiementDao.mettreAJourStatut(conn, pOpt.get().getId(), StatutPaiement.REMBOURSE);
                }
            }
            return null;
        });
    }

    /**
     * RG-06 : passe en EXPIREE les commandes non payées au-delà de 15 minutes et libère le stock réservé.
     */
    public int expirerCommandesNonPayees(LocalDateTime maintenant) {
        List<Commande> expirables = commandeDao.listerCommandesExpirables(maintenant);
        int compteur = 0;
        for (Commande cmd : expirables) {
            txRunner.executer(conn -> {
                for (SousCommande sc : cmd.getSousCommandes()) {
                    commandeDao.mettreAJourStatutSousCommande(conn, sc.getId(), StatutSousCommande.ANNULEE);
                    for (LigneCommande lc : sc.getLignes()) {
                        offreDao.libererStockReserve(conn, lc.getOffreId(), lc.getQuantite());
                        offreDao.enregistrerMouvement(conn, new MouvementStock(
                                lc.getOffreId(), TypeMouvementStock.LIBERATION, lc.getQuantite(),
                                "Expiration commande " + cmd.getReference()));
                    }
                }
                commandeDao.mettreAJourStatutCommande(conn, cmd.getId(), StatutCommande.EXPIREE);
                return null;
            });
            compteur++;
        }
        return compteur;
    }

    public List<Commande> listerMesCommandes(int limite, int offset) {
        Utilisateur client = authService.exigerRole(Role.CLIENT);
        return commandeDao.listerParClient(client.getId(), limite, offset);
    }

    public List<SousCommande> listerSousCommandesBoutique(Long boutiqueId, int limite, int offset) {
        authService.exigerRole(Role.VENDEUR);
        return commandeDao.listerSousCommandesParBoutique(boutiqueId, limite, offset);
    }
}
