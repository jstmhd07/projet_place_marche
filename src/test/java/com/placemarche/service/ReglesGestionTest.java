package com.placemarche.service;

import com.placemarche.dao.memoire.InMemoryRepositories;
import com.placemarche.modele.Adresse;
import com.placemarche.modele.Avis;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.Commande;
import com.placemarche.modele.EtatProduit;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.Offre;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.PanierItem;
import com.placemarche.modele.Produit;
import com.placemarche.modele.RechercheFacettes;
import com.placemarche.modele.ReleveVendeur;
import com.placemarche.modele.Role;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutPaiement;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.exception.AccesRefuseException;
import com.placemarche.service.exception.ConcurrenceException;
import com.placemarche.service.exception.MetierException;
import com.placemarche.service.exception.StockInsuffisantException;
import com.placemarche.service.exception.TransitionStatutInvalideException;
import com.placemarche.service.externe.SimulateurPasserellePaiement;
import com.placemarche.service.externe.SimulateurTransporteur;
import com.placemarche.util.PasswordHasher;
import com.placemarche.util.SessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Couverture complète des règles de gestion RG-01 à RG-15 et des modules C, D, E, F, G.
 */
class ReglesGestionTest {
    private InMemoryRepositories repo;
    private SessionManager session;
    private SimulateurPasserellePaiement passerelle;
    private AuthService authService;
    private BoutiqueService boutiqueService;
    private CatalogueService catalogueService;
    private CommandeService commandeService;
    private PaiementService paiementService;
    private LivraisonService livraisonService;

    private Utilisateur client;
    private Adresse adresseClient;
    private Categorie catInfo;
    private Produit produit1;

    @BeforeEach
    void setUp() {
        repo = new InMemoryRepositories();
        session = new SessionManager();
        passerelle = new SimulateurPasserellePaiement();
        SimulateurTransporteur transporteur = new SimulateurTransporteur();

        authService = new AuthService(repo.utilisateurDao, session);
        boutiqueService = new BoutiqueService(repo.boutiqueDao, repo.offreDao, repo.txRunner, authService);
        catalogueService = new CatalogueService(repo.catalogueDao, repo.offreDao, boutiqueService, repo.txRunner, authService);
        commandeService = new CommandeService(repo.offreDao, repo.boutiqueDao, repo.catalogueDao,
                repo.commandeDao, repo.paiementDao, passerelle, repo.txRunner, authService);
        paiementService = new PaiementService(repo.commandeDao, repo.offreDao, repo.paiementDao,
                repo.boutiqueDao, passerelle, repo.txRunner, authService);
        livraisonService = new LivraisonService(repo.commandeDao, repo.boutiqueDao, repo.livraisonDao,
                transporteur, repo.txRunner, authService);

        repo.utilisateurDao.creer(new Utilisateur(null, "Admin", "admin@test.sn",
                PasswordHasher.hash("Passer123!"), "770000000", Role.ADMIN));
        client = authService.inscrire("Client Test", "client@test.sn", "Passer123!", "770000001", Role.CLIENT);
        authService.inscrire("Vendeur 1", "v1@test.sn", "Passer123!", "770000002", Role.VENDEUR);
        authService.inscrire("Vendeur 2", "v2@test.sn", "Passer123!", "770000003", Role.VENDEUR);

        authService.connecter("client@test.sn", "Passer123!");
        adresseClient = authService.ajouterAdresse("Maison", "Sacré Coeur", "Dakar", "Sénégal", true);

        authService.connecter("admin@test.sn", "Passer123!");
        catInfo = catalogueService.creerCategorie(null, "Informatique", new BigDecimal("0.12"));
        produit1 = catalogueService.creerProduit(catInfo.getId(), "Clavier mécanique", "AZERTY RGB", "Logitech", "{\"couleur\":\"Noir\"}");
        authService.deconnecter();
    }

    @Test
    void rg01_seuleBoutiqueValideePublieEtSuspensionDesactiveOffres() {
        authService.connecter("v1@test.sn", "Passer123!");
        Boutique b = boutiqueService.demanderOuverture("Boutique V1", "Desc", "OM-123");
        assertEquals(StatutBoutique.EN_ATTENTE, b.getStatut());

        assertThrows(MetierException.class, () ->
                catalogueService.publierOffre(produit1.getId(), new BigDecimal("25000"), EtatProduit.NEUF, 5, 1));

        authService.connecter("admin@test.sn", "Passer123!");
        boutiqueService.validerBoutique(b.getId());

        authService.connecter("v1@test.sn", "Passer123!");
        Offre offre = catalogueService.publierOffre(produit1.getId(), new BigDecimal("25000"), EtatProduit.NEUF, 5, 1);
        assertTrue(offre.isActive());

        authService.connecter("admin@test.sn", "Passer123!");
        boutiqueService.suspendreBoutique(b.getId());
        assertFalse(repo.offreDao.trouverParId(offre.getId()).orElseThrow().isActive());
    }

    @Test
    void rg02_uniciteOffreParVendeurProduitEtEtat() {
        Boutique b = creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        authService.connecter("v1@test.sn", "Passer123!");
        catalogueService.publierOffre(produit1.getId(), new BigDecimal("25000"), EtatProduit.NEUF, 5, 1);

        assertThrows(MetierException.class, () ->
                catalogueService.publierOffre(produit1.getId(), new BigDecimal("24000"), EtatProduit.NEUF, 3, 1));

        Offre occasion = catalogueService.publierOffre(produit1.getId(), new BigDecimal("18000"), EtatProduit.OCCASION, 2, 1);
        assertEquals(b.getId(), occasion.getBoutiqueId());
    }

    @Test
    void rg03_rg04_stockDisponibleEtRefusCommandeSiInsuffisant() {
        creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        authService.connecter("v1@test.sn", "Passer123!");
        Offre offre = catalogueService.publierOffre(produit1.getId(), new BigDecimal("25000"), EtatProduit.NEUF, 3, 1);

        authService.connecter("client@test.sn", "Passer123!");
        assertThrows(StockInsuffisantException.class, () ->
                commandeService.passerCommande(adresseClient.getId(), List.of(new PanierItem(client.getId(), offre.getId(), 4))));
    }

    @Test
    void rg05_ef17_decoupageMultiVendeursEtPrixFige() {
        Boutique b1 = creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        Boutique b2 = creerEtValiderBoutique("v2@test.sn", "Boutique V2");

        authService.connecter("v1@test.sn", "Passer123!");
        Offre o1 = catalogueService.publierOffre(produit1.getId(), new BigDecimal("20000"), EtatProduit.NEUF, 5, 1);

        authService.connecter("v2@test.sn", "Passer123!");
        Offre o2 = catalogueService.publierOffre(produit1.getId(), new BigDecimal("30000"), EtatProduit.NEUF, 5, 1);

        authService.connecter("client@test.sn", "Passer123!");
        Commande cmd = commandeService.passerCommande(adresseClient.getId(), List.of(
                new PanierItem(client.getId(), o1.getId(), 2),
                new PanierItem(client.getId(), o2.getId(), 1)
        ));

        assertEquals(2, cmd.getSousCommandes().size());
        assertEquals(0, new BigDecimal("70000.00").compareTo(cmd.getMontantTotal()));

        o1.setPrix(new BigDecimal("99000"));
        LigneCommande lc1 = cmd.getSousCommandes().stream()
                .filter(sc -> sc.getBoutiqueId().equals(b1.getId()))
                .findFirst().orElseThrow().getLignes().get(0);
        assertEquals(0, new BigDecimal("20000.00").compareTo(lc1.getPrixUnitaireFige()));
        assertEquals(b2.getId(), cmd.getSousCommandes().get(1).getBoutiqueId());
    }

    @Test
    void rg06_expirationApres15MinutesLibereStock() {
        creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        authService.connecter("v1@test.sn", "Passer123!");
        Offre o = catalogueService.publierOffre(produit1.getId(), new BigDecimal("10000"), EtatProduit.NEUF, 5, 1);

        authService.connecter("client@test.sn", "Passer123!");
        Commande cmd = commandeService.passerCommande(adresseClient.getId(), List.of(new PanierItem(client.getId(), o.getId(), 2)));
        assertEquals(3, repo.offreDao.trouverParId(o.getId()).orElseThrow().getStockDisponible());

        int expirees = commandeService.expirerCommandesNonPayees(cmd.getDateCreation().plusMinutes(16));
        assertEquals(1, expirees);
        assertEquals(StatutCommande.EXPIREE, repo.commandeDao.trouverCommandeParId(cmd.getId()).orElseThrow().getStatut());
        assertEquals(5, repo.offreDao.trouverParId(o.getId()).orElseThrow().getStockDisponible());
    }

    @Test
    void rg07_concurrenceMultiThreadDerniereUnite() throws Exception {
        creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        authService.connecter("v1@test.sn", "Passer123!");
        Offre offre = catalogueService.publierOffre(produit1.getId(), new BigDecimal("50000"), EtatProduit.NEUF, 1, 1);

        Utilisateur client2 = authService.inscrire("Client 2", "c2@test.sn", "Passer123!", "770000099", Role.CLIENT);
        SessionManager s1 = new SessionManager();
        s1.connecter(client);
        SessionManager s2 = new SessionManager();
        s2.connecter(client2);

        CommandeService cs1 = new CommandeService(repo.offreDao, repo.boutiqueDao, repo.catalogueDao,
                repo.commandeDao, repo.txRunner, new AuthService(repo.utilisateurDao, s1));
        CommandeService cs2 = new CommandeService(repo.offreDao, repo.boutiqueDao, repo.catalogueDao,
                repo.commandeDao, repo.txRunner, new AuthService(repo.utilisateurDao, s2));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch pret = new CountDownLatch(2);
        CountDownLatch depart = new CountDownLatch(1);

        Future<Boolean> f1 = pool.submit(() -> {
            pret.countDown();
            depart.await();
            try {
                cs1.passerCommande(adresseClient.getId(), List.of(new PanierItem(client.getId(), offre.getId(), 1)));
                return true;
            } catch (ConcurrenceException | StockInsuffisantException e) {
                return false;
            }
        });

        Future<Boolean> f2 = pool.submit(() -> {
            pret.countDown();
            depart.await();
            try {
                cs2.passerCommande(adresseClient.getId(), List.of(new PanierItem(client2.getId(), offre.getId(), 1)));
                return true;
            } catch (ConcurrenceException | StockInsuffisantException e) {
                return false;
            }
        });

        pret.await();
        depart.countDown();
        assertTrue(f1.get() ^ f2.get(), "Un seul client doit obtenir la dernière unité (RG-07)");
        pool.shutdown();
        assertEquals(0, repo.offreDao.trouverParId(offre.getId()).orElseThrow().getStockDisponible());
    }

    @Test
    void rg08_rg09_prioriteCommissionEtCalculBigDecimal() {
        Boutique b = new Boutique();
        b.setTauxCommission(new BigDecimal("0.08"));
        Categorie c = new Categorie(1L, null, "Info", new BigDecimal("0.12"));

        assertEquals(new BigDecimal("0.08"), commandeService.determinerTauxCommission(b, c));
        b.setTauxCommission(null);
        assertEquals(new BigDecimal("0.12"), commandeService.determinerTauxCommission(b, c));
        c.setTauxCommission(null);
        assertEquals(new BigDecimal("0.10"), commandeService.determinerTauxCommission(b, c));

        LigneCommande ligne = new LigneCommande(1L, 2, new BigDecimal("10000"), new BigDecimal("0.08"));
        assertEquals(0, new BigDecimal("1600.00").compareTo(ligne.getMontantCommission()));
        assertEquals(0, new BigDecimal("18400.00").compareTo(ligne.getMontantNetVendeur()));
    }

    @Test
    void rg10_rg11_paiementIdempotentRemboursementEtAnnulation() {
        creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        authService.connecter("v1@test.sn", "Passer123!");
        Offre o = catalogueService.publierOffre(produit1.getId(), new BigDecimal("15000"), EtatProduit.NEUF, 10, 2);

        authService.connecter("client@test.sn", "Passer123!");
        Commande cmd = commandeService.passerCommande(adresseClient.getId(), List.of(new PanierItem(client.getId(), o.getId(), 2)));

        Paiement p1 = paiementService.payerCommande(cmd.getId(), "SIM");
        assertEquals(StatutPaiement.SUCCES, p1.getStatut());
        assertEquals(8, repo.offreDao.trouverParId(o.getId()).orElseThrow().getStockPhysique());

        // Deuxième confirmation avec le même identifiant : idempotence RG-10 (stock reste 8)
        Paiement p2 = paiementService.confirmerPaiement(cmd.getId(), p1.getReferenceTransaction(), "SIM");
        assertEquals(p1.getId(), p2.getId());
        assertEquals(8, repo.offreDao.trouverParId(o.getId()).orElseThrow().getStockPhysique());

        // Annulation d'une commande payée non expédiée -> remboursement + retour stock (RG-11)
        commandeService.annulerCommande(cmd.getId());
        assertEquals(StatutCommande.ANNULEE, repo.commandeDao.trouverCommandeParId(cmd.getId()).orElseThrow().getStatut());
        assertEquals(StatutPaiement.REMBOURSE, repo.paiementDao.trouverParCommandeId(cmd.getId()).orElseThrow().getStatut());
        assertEquals(10, repo.offreDao.trouverParId(o.getId()).orElseThrow().getStockPhysique());
    }

    @Test
    void rg12_rg13_rg14_livraisonCompleteTransitionsEtAvisUnique() {
        creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        authService.connecter("v1@test.sn", "Passer123!");
        Offre o = catalogueService.publierOffre(produit1.getId(), new BigDecimal("15000"), EtatProduit.NEUF, 5, 1);

        authService.connecter("client@test.sn", "Passer123!");
        Commande cmd = commandeService.passerCommande(adresseClient.getId(), List.of(new PanierItem(client.getId(), o.getId(), 1)));
        paiementService.payerCommande(cmd.getId(), "SIM");

        SousCommande sc = cmd.getSousCommandes().get(0);
        LigneCommande lc = sc.getLignes().get(0);

        // RG-14 : avis refusé avant livraison
        assertThrows(MetierException.class, () -> livraisonService.laisserAvis(sc.getId(), lc.getId(), 5, "Top"));

        // RG-13 : transition directe PAYEE -> LIVREE refusée
        authService.connecter("v1@test.sn", "Passer123!");
        assertThrows(TransitionStatutInvalideException.class, () -> livraisonService.simulerLivraisonComplete(sc.getId()));

        Expedition exp = livraisonService.expedierSousCommande(sc.getId(), "DHL");
        assertNotNull(exp.getNumeroSuivi());

        // RG-11 : client ne peut plus annuler une commande expédiée
        authService.connecter("client@test.sn", "Passer123!");
        assertThrows(MetierException.class, () -> commandeService.annulerCommande(cmd.getId()));

        livraisonService.simulerLivraisonComplete(sc.getId());
        assertEquals(StatutCommande.LIVREE, repo.commandeDao.trouverCommandeParId(cmd.getId()).orElseThrow().getStatut());
        assertEquals(StatutSousCommande.LIVREE, repo.commandeDao.trouverSousCommandeParId(sc.getId()).orElseThrow().getStatut());

        // RG-14 : avis autorisé après livraison, une seule fois
        Avis avis = livraisonService.laisserAvis(sc.getId(), lc.getId(), 5, "Excellent clavier !");
        assertEquals(5, avis.getNote());
        assertThrows(MetierException.class, () -> livraisonService.laisserAvis(sc.getId(), lc.getId(), 4, "Doublon"));

        // Vérification EF-23 relevé vendeur
        authService.connecter("v1@test.sn", "Passer123!");
        ReleveVendeur rel = paiementService.genererReleveVendeur(LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
        assertEquals(1, rel.getNombreSousCommandes());
        assertEquals(0, new BigDecimal("15000.00").compareTo(rel.getChiffreAffairesBrut()));
    }

    @Test
    void ef09_ef12_rechercheFacettesEtPaginationCurseur() {
        creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        authService.connecter("v1@test.sn", "Passer123!");
        catalogueService.publierOffre(produit1.getId(), new BigDecimal("25000"), EtatProduit.NEUF, 4, 1);

        RechercheFacettes.Critere crit = new RechercheFacettes.Critere();
        crit.setMotCle("Clavier");
        crit.setUniquementDisponibles(true);
        RechercheFacettes.Resultat res = catalogueService.rechercherAvecFacettes(crit);
        assertEquals(1, res.getTotalResultats());
        assertEquals(1L, res.getFacetteCategories().get("Informatique"));
        assertFalse(catalogueService.listerOffresParCurseur(0L, 10).isEmpty());
    }

    @Test
    void ef16_panierPersisteEtVerificationStock() {
        creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        authService.connecter("v1@test.sn", "Passer123!");
        Offre o = catalogueService.publierOffre(produit1.getId(), new BigDecimal("25000"), EtatProduit.NEUF, 3, 1);

        PanierService panierService = new PanierService(repo.panierDao, repo.offreDao, authService);
        authService.connecter("client@test.sn", "Passer123!");
        panierService.ajouterOuMettreAJour(o.getId(), 2);
        assertEquals(1, panierService.listerMonPanier().size());
        assertEquals(2, panierService.listerMonPanier().get(0).getQuantite());

        assertThrows(StockInsuffisantException.class, () -> panierService.ajouterOuMettreAJour(o.getId(), 5));
        panierService.retirerLigne(o.getId());
        assertTrue(panierService.listerMonPanier().isEmpty());
    }

    @Test
    void rg15_hachagePbkdf2EtIsolationVendeur() {
        String hash = PasswordHasher.hash("Secret123!");
        assertTrue(PasswordHasher.verifier("Secret123!", hash));
        assertFalse(PasswordHasher.verifier("MauvaisMdp", hash));

        creerEtValiderBoutique("v1@test.sn", "Boutique V1");
        creerEtValiderBoutique("v2@test.sn", "Boutique V2");
        authService.connecter("v1@test.sn", "Passer123!");
        Offre offreV1 = catalogueService.publierOffre(produit1.getId(), new BigDecimal("25000"), EtatProduit.NEUF, 5, 1);

        // Vendeur 2 ne peut pas modifier le stock de Vendeur 1 (RG-15)
        authService.connecter("v2@test.sn", "Passer123!");
        assertThrows(AccesRefuseException.class, () -> catalogueService.ajusterStock(offreV1.getId(), 5, "Piratage"));

        authService.connecter("client@test.sn", "Passer123!");
        assertThrows(AccesRefuseException.class, () -> boutiqueService.listerBoutiques(10, 0));
    }

    private Boutique creerEtValiderBoutique(String emailVendeur, String nomBoutique) {
        authService.connecter(emailVendeur, "Passer123!");
        Boutique b = boutiqueService.demanderOuverture(nomBoutique, "Description", "WAVE-000");
        authService.connecter("admin@test.sn", "Passer123!");
        boutiqueService.validerBoutique(b.getId());
        return repo.boutiqueDao.trouverParId(b.getId()).orElseThrow();
    }
}
