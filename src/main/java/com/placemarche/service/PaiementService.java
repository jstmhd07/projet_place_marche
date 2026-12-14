package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.PaiementDao;
import com.placemarche.dao.TransactionRunner;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Commande;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.ReleveVendeur;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutPaiement;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.TypeMouvementStock;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.exception.AccesRefuseException;
import com.placemarche.service.exception.MetierException;
import com.placemarche.service.externe.PasserellePaiement;
import com.placemarche.util.JournalLogger;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Paiement des commandes via passerelle en mode test, idempotence (RG-10),
 * décrémentation définitive du stock (EF-14) et relevés vendeurs (EF-23).
 */
public class PaiementService {
    private final CommandeDao commandeDao;
    private final OffreDao offreDao;
    private final PaiementDao paiementDao;
    private final BoutiqueDao boutiqueDao;
    private final PasserellePaiement passerelle;
    private final TransactionRunner txRunner;
    private final AuthService authService;

    public PaiementService(CommandeDao commandeDao, OffreDao offreDao, PaiementDao paiementDao,
                           BoutiqueDao boutiqueDao, PasserellePaiement passerelle,
                           TransactionRunner txRunner, AuthService authService) {
        this.commandeDao = commandeDao;
        this.offreDao = offreDao;
        this.paiementDao = paiementDao;
        this.boutiqueDao = boutiqueDao;
        this.passerelle = passerelle;
        this.txRunner = txRunner;
        this.authService = authService;
    }

    public Paiement payerCommande(Long commandeId, String fournisseur) {
        Utilisateur client = authService.exigerRole(Role.CLIENT);
        Commande cmd = commandeDao.trouverCommandeParId(commandeId)
                .orElseThrow(() -> new MetierException("Commande introuvable."));
        if (!cmd.getClientId().equals(client.getId())) {
            throw new AccesRefuseException("Vous ne pouvez payer que vos propres commandes.");
        }
        if (cmd.getStatut() != StatutCommande.EN_ATTENTE) {
            throw new MetierException("Cette commande ne peut plus être payée (statut : " + cmd.getStatut() + ").");
        }
        if (cmd.estExpirable(LocalDateTime.now())) {
            throw new MetierException("La commande a expiré après 15 minutes (RG-06).");
        }

        PasserellePaiement.ResultatTransaction init = passerelle.initierPaiement(cmd.getReference(), cmd.getMontantTotal());
        PasserellePaiement.ResultatTransaction verif = passerelle.verifierStatut(init.referenceTransaction());

        if (verif.statut() != StatutPaiement.SUCCES) {
            return txRunner.executer(conn -> {
                Paiement echec = new Paiement();
                echec.setCommandeId(cmd.getId());
                echec.setReferenceTransaction(verif.referenceTransaction());
                echec.setFournisseur(fournisseur != null ? fournisseur : "SIMULATEUR");
                echec.setMontant(cmd.getMontantTotal());
                echec.setStatut(StatutPaiement.ECHEC);
                return paiementDao.enregistrer(conn, echec);
            });
        }

        return confirmerPaiement(cmd.getId(), verif.referenceTransaction(), fournisseur);
    }

    /**
     * RG-10 : la confirmation d'un paiement est idempotente sur referenceTransaction.
     */
    public Paiement confirmerPaiement(Long commandeId, String referenceTransaction, String fournisseur) {
        Optional<Paiement> existant = paiementDao.trouverParReferenceTransaction(referenceTransaction);
        if (existant.isPresent()) {
            return existant.get();
        }

        Commande cmd = commandeDao.trouverCommandeParId(commandeId)
                .orElseThrow(() -> new MetierException("Commande introuvable."));

        return txRunner.executer(conn -> {
            Paiement paiement = new Paiement();
            paiement.setCommandeId(cmd.getId());
            paiement.setReferenceTransaction(referenceTransaction);
            paiement.setFournisseur(fournisseur != null ? fournisseur : "SIMULATEUR");
            paiement.setMontant(cmd.getMontantTotal());
            paiement.setStatut(StatutPaiement.SUCCES);
            Paiement enregistre = paiementDao.enregistrer(conn, paiement);

            commandeDao.mettreAJourStatutCommande(conn, cmd.getId(), StatutCommande.PAYEE);
            for (SousCommande sc : cmd.getSousCommandes()) {
                commandeDao.mettreAJourStatutSousCommande(conn, sc.getId(), StatutSousCommande.PAYEE);
                for (LigneCommande lc : sc.getLignes()) {
                    offreDao.decrementerStockDefinitif(conn, lc.getOffreId(), lc.getQuantite());
                    offreDao.enregistrerMouvement(conn, new MouvementStock(
                            lc.getOffreId(), TypeMouvementStock.SORTIE, lc.getQuantite(),
                            "Paiement confirmé " + cmd.getReference()));

                    offreDao.trouverParId(lc.getOffreId()).ifPresent(o -> {
                        if (o.estSousSeuilAlerte()) {
                            JournalLogger.journaliser("ALERTE_STOCK",
                                    "Offre #" + o.getId() + " (" + o.getNomProduit() + ") sous seuil d'alerte : " + o.getStockPhysique());
                        }
                    });
                }
            }
            return enregistre;
        });
    }

    /**
     * EF-23 : relevé financier vendeur sur une période donnée.
     */
    public ReleveVendeur genererReleveVendeur(LocalDateTime debut, LocalDateTime fin) {
        Utilisateur vendeur = authService.exigerRole(Role.VENDEUR);
        Boutique boutique = boutiqueDao.trouverParVendeurId(vendeur.getId())
                .orElseThrow(() -> new MetierException("Boutique introuvable."));

        List<SousCommande> scList = commandeDao.listerSousCommandesPayeesParBoutique(boutique.getId(), debut, fin);
        ReleveVendeur releve = new ReleveVendeur();
        releve.setBoutiqueId(boutique.getId());
        releve.setNomBoutique(boutique.getNom());
        releve.setDebut(debut);
        releve.setFin(fin);
        releve.setNombreSousCommandes(scList.size());
        releve.setChiffreAffairesBrut(scList.stream().map(SousCommande::getSousTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        releve.setTotalCommissions(scList.stream().map(SousCommande::getTotalCommission).reduce(BigDecimal.ZERO, BigDecimal::add));
        releve.setMontantNetAReverser(scList.stream().map(SousCommande::getNetVendeur).reduce(BigDecimal.ZERO, BigDecimal::add));
        return releve;
    }

    /**
     * EF-31 : total des commissions perçues par la plateforme pour le tableau de bord administrateur.
     */
    public BigDecimal calculerTotalCommissionsPlateforme() {
        authService.exigerRole(Role.ADMIN);
        return commandeDao.listerToutesSousCommandes(50, 0).stream()
                .filter(sc -> sc.getStatut() == StatutSousCommande.PAYEE
                        || sc.getStatut() == StatutSousCommande.EN_PREPARATION
                        || sc.getStatut() == StatutSousCommande.EXPEDIEE
                        || sc.getStatut() == StatutSousCommande.LIVREE)
                .map(SousCommande::getTotalCommission)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
