package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.LivraisonDao;
import com.placemarche.dao.TransactionRunner;
import com.placemarche.modele.Avis;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Commande;
import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutExpedition;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.exception.AccesRefuseException;
import com.placemarche.service.exception.MetierException;
import com.placemarche.service.exception.TransitionStatutInvalideException;
import com.placemarche.service.externe.TransporteurClient;

import java.util.List;
import java.util.Optional;

/**
 * Gestion des expéditions, transitions RG-12/RG-13, suivi transporteur (EF-25..EF-27)
 * et dépôt d'avis client (EF-28, RG-14).
 */
public class LivraisonService {
    private final CommandeDao commandeDao;
    private final BoutiqueDao boutiqueDao;
    private final LivraisonDao livraisonDao;
    private final TransporteurClient transporteurClient;
    private final TransactionRunner txRunner;
    private final AuthService authService;

    public LivraisonService(CommandeDao commandeDao, BoutiqueDao boutiqueDao, LivraisonDao livraisonDao,
                            TransporteurClient transporteurClient, TransactionRunner txRunner, AuthService authService) {
        this.commandeDao = commandeDao;
        this.boutiqueDao = boutiqueDao;
        this.livraisonDao = livraisonDao;
        this.transporteurClient = transporteurClient;
        this.txRunner = txRunner;
        this.authService = authService;
    }

    public void passerEnPreparation(Long sousCommandeId) {
        SousCommande sc = exigerProprietaireSousCommande(sousCommandeId);
        verifierTransition(sc, StatutSousCommande.EN_PREPARATION);
        txRunner.executer(conn -> {
            commandeDao.mettreAJourStatutSousCommande(conn, sc.getId(), StatutSousCommande.EN_PREPARATION);
            commandeDao.mettreAJourStatutCommande(conn, sc.getCommandeId(), StatutCommande.EN_PREPARATION);
            return null;
        });
    }

    public Expedition expedierSousCommande(Long sousCommandeId, String transporteur) {
        SousCommande sc = exigerProprietaireSousCommande(sousCommandeId);
        if (sc.getStatut() == StatutSousCommande.PAYEE) {
            passerEnPreparation(sousCommandeId);
            sc = commandeDao.trouverSousCommandeParId(sousCommandeId).orElseThrow();
        }
        verifierTransition(sc, StatutSousCommande.EXPEDIEE);

        String nomTransporteur = (transporteur == null || transporteur.isBlank()) ? "ChronoPost SN" : transporteur.trim();
        String numeroSuivi = transporteurClient.genererNumeroSuivi(nomTransporteur, sc.getId());

        SousCommande finalSc = sc;
        return txRunner.executer(conn -> {
            Expedition exp = new Expedition();
            exp.setSousCommandeId(finalSc.getId());
            exp.setTransporteur(nomTransporteur);
            exp.setNumeroSuivi(numeroSuivi);
            exp.setStatutActuel(StatutExpedition.EXPEDIEE);
            Expedition creee = livraisonDao.creerExpedition(conn, exp);

            EvenementSuivi evtPrep = new EvenementSuivi(creee.getId(), StatutExpedition.PREPAREE, "Boutique", "Bon de préparation édité");
            EvenementSuivi evtExp = new EvenementSuivi(creee.getId(), StatutExpedition.EXPEDIEE, "Hub " + nomTransporteur, "Colis remis au transporteur");
            livraisonDao.ajouterEvenement(conn, evtPrep);
            livraisonDao.ajouterEvenement(conn, evtExp);

            commandeDao.mettreAJourStatutSousCommande(conn, finalSc.getId(), StatutSousCommande.EXPEDIEE);
            commandeDao.mettreAJourStatutCommande(conn, finalSc.getCommandeId(), StatutCommande.EXPEDIEE);
            return livraisonDao.trouverExpeditionParSousCommande(finalSc.getId()).orElse(creee);
        });
    }

    /**
     * EF-26 & RG-12 : simule les événements du transporteur jusqu'à LIVREE.
     */
    public Expedition simulerLivraisonComplete(Long sousCommandeId) {
        authService.exigerConnecte();
        SousCommande sc = commandeDao.trouverSousCommandeParId(sousCommandeId)
                .orElseThrow(() -> new MetierException("Sous-commande introuvable."));
        verifierTransition(sc, StatutSousCommande.LIVREE);
        Expedition exp = livraisonDao.trouverExpeditionParSousCommande(sousCommandeId)
                .orElseThrow(() -> new MetierException("Aucune expédition créée pour cette sous-commande."));

        txRunner.executer(conn -> {
            List<EvenementSuivi> progression = transporteurClient.produireProgression(exp.getId(), exp.getTransporteur());
            for (EvenementSuivi evt : progression) {
                if (evt.getStatut() == StatutExpedition.EN_TRANSIT || evt.getStatut() == StatutExpedition.LIVREE) {
                    livraisonDao.ajouterEvenement(conn, evt);
                }
            }
            livraisonDao.mettreAJourStatutExpedition(conn, exp.getId(), StatutExpedition.LIVREE);
            commandeDao.mettreAJourStatutSousCommande(conn, sc.getId(), StatutSousCommande.LIVREE);

            // RG-12 : commande LIVREE quand toutes ses sous-commandes le sont
            Commande parente = commandeDao.trouverCommandeParId(sc.getCommandeId()).orElseThrow();
            boolean toutesLivrees = parente.getSousCommandes().stream()
                    .allMatch(s -> s.getId().equals(sc.getId()) || s.getStatut() == StatutSousCommande.LIVREE);
            if (toutesLivrees) {
                commandeDao.mettreAJourStatutCommande(conn, parente.getId(), StatutCommande.LIVREE);
            }
            return null;
        });

        return livraisonDao.trouverExpeditionParSousCommande(sousCommandeId).orElseThrow();
    }

    public Optional<Expedition> consulterSuivi(Long sousCommandeId) {
        return livraisonDao.trouverExpeditionParSousCommande(sousCommandeId);
    }

    /**
     * EF-28 & RG-14 : avis autorisé uniquement sur une ligne d'une sous-commande LIVREE, une seule fois.
     */
    public Avis laisserAvis(Long sousCommandeId, Long ligneCommandeId, int note, String commentaire) {
        Utilisateur client = authService.exigerRole(Role.CLIENT);
        if (note < 1 || note > 5) {
            throw new MetierException("La note doit être comprise entre 1 et 5.");
        }
        SousCommande sc = commandeDao.trouverSousCommandeParId(sousCommandeId)
                .orElseThrow(() -> new MetierException("Sous-commande introuvable."));
        Commande cmd = commandeDao.trouverCommandeParId(sc.getCommandeId())
                .orElseThrow(() -> new MetierException("Commande introuvable."));
        if (!cmd.getClientId().equals(client.getId())) {
            throw new AccesRefuseException("Vous ne pouvez noter que vos propres achats.");
        }
        if (sc.getStatut() != StatutSousCommande.LIVREE) {
            throw new MetierException("Un avis n'est autorisé qu'après livraison (sous-commande LIVREE, RG-14).");
        }
        LigneCommande ligne = sc.getLignes().stream()
                .filter(l -> l.getId().equals(ligneCommandeId))
                .findFirst()
                .orElseThrow(() -> new MetierException("Ligne de commande introuvable."));

        if (livraisonDao.existeAvisPourLigne(ligneCommandeId)) {
            throw new MetierException("Un avis a déjà été déposé pour cette ligne de commande (RG-14).");
        }

        Avis avis = new Avis();
        avis.setClientId(client.getId());
        avis.setOffreId(ligne.getOffreId());
        avis.setLigneCommandeId(ligneCommandeId);
        avis.setNote(note);
        avis.setCommentaire(commentaire != null ? commentaire.trim() : "");
        return livraisonDao.creerAvis(avis);
    }

    public List<Avis> listerAvisOffre(Long offreId) {
        return livraisonDao.listerAvisOffre(offreId, 20, 0);
    }

    private SousCommande exigerProprietaireSousCommande(Long sousCommandeId) {
        Utilisateur vendeur = authService.exigerRole(Role.VENDEUR);
        Boutique b = boutiqueDao.trouverParVendeurId(vendeur.getId())
                .orElseThrow(() -> new MetierException("Boutique introuvable."));
        SousCommande sc = commandeDao.trouverSousCommandeParId(sousCommandeId)
                .orElseThrow(() -> new MetierException("Sous-commande introuvable."));
        if (!sc.getBoutiqueId().equals(b.getId())) {
            throw new AccesRefuseException("Un vendeur n'accède qu'à ses propres sous-commandes (RG-15).");
        }
        return sc;
    }

    private void verifierTransition(SousCommande sc, StatutSousCommande cible) {
        if (!sc.getStatut().peutTransitionnerVers(cible)) {
            throw new TransitionStatutInvalideException(
                    "Transition interdite (RG-13) : " + sc.getStatut() + " -> " + cible);
        }
    }
}
