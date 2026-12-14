package com.placemarche.ui;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.CatalogueDao;
import com.placemarche.dao.CommandeDao;
import com.placemarche.dao.LivraisonDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.PaiementDao;
import com.placemarche.dao.PanierDao;
import com.placemarche.dao.TransactionRunner;
import com.placemarche.dao.UtilisateurDao;
import com.placemarche.dao.jdbc.BoutiqueDaoJdbc;
import com.placemarche.dao.jdbc.CatalogueDaoJdbc;
import com.placemarche.dao.jdbc.CommandeDaoJdbc;
import com.placemarche.dao.jdbc.JdbcTransactionRunner;
import com.placemarche.dao.jdbc.LivraisonDaoJdbc;
import com.placemarche.dao.jdbc.OffreDaoJdbc;
import com.placemarche.dao.jdbc.PaiementDaoJdbc;
import com.placemarche.dao.jdbc.PanierDaoJdbc;
import com.placemarche.dao.jdbc.UtilisateurDaoJdbc;
import com.placemarche.dao.memoire.InMemoryRepositories;
import com.placemarche.service.AuthService;
import com.placemarche.service.BoutiqueService;
import com.placemarche.service.CatalogueService;
import com.placemarche.service.CommandeService;
import com.placemarche.service.LivraisonService;
import com.placemarche.service.PaiementService;
import com.placemarche.service.PanierService;
import com.placemarche.service.externe.PasserellePaiement;
import com.placemarche.service.externe.SimulateurPasserellePaiement;
import com.placemarche.service.externe.SimulateurTransporteur;
import com.placemarche.service.externe.TransporteurClient;
import com.placemarche.util.ConnectionPool;
import com.placemarche.util.SessionManager;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Point d'entrée de l'application desktop Swing.
 */
public class MainApp {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }

            boolean modeDemo = false;
            UtilisateurDao utilisateurDao;
            BoutiqueDao boutiqueDao;
            CatalogueDao catalogueDao;
            OffreDao offreDao;
            CommandeDao commandeDao;
            PaiementDao paiementDao;
            LivraisonDao livraisonDao;
            PanierDao panierDao;
            TransactionRunner txRunner;

            ConnectionPool pool = new ConnectionPool();
            boolean mysqlDisponible = false;
            try (Connection testConn = pool.emprunter()) {
                mysqlDisponible = testConn != null && testConn.isValid(2);
            } catch (Exception ignored) {
                mysqlDisponible = false;
            }

            if (mysqlDisponible) {
                utilisateurDao = new UtilisateurDaoJdbc(pool);
                boutiqueDao = new BoutiqueDaoJdbc(pool);
                catalogueDao = new CatalogueDaoJdbc(pool);
                offreDao = new OffreDaoJdbc(pool);
                commandeDao = new CommandeDaoJdbc(pool);
                paiementDao = new PaiementDaoJdbc(pool);
                livraisonDao = new LivraisonDaoJdbc(pool);
                panierDao = new PanierDaoJdbc(pool);
                txRunner = new JdbcTransactionRunner(pool);
            } else {
                int choix = JOptionPane.showConfirmDialog(
                        null,
                        "Base MySQL inaccessible (vérifiez config.properties et schema.sql).\n" +
                        "Voulez-vous démarrer en MODE DÉMONSTRATION (données en mémoire) ?",
                        "Connexion MySQL",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE);
                if (choix != JOptionPane.YES_OPTION) {
                    System.exit(0);
                    return;
                }
                modeDemo = true;
                InMemoryRepositories mem = new InMemoryRepositories();
                mem.peuplerDonneesDemo();
                utilisateurDao = mem.utilisateurDao;
                boutiqueDao = mem.boutiqueDao;
                catalogueDao = mem.catalogueDao;
                offreDao = mem.offreDao;
                commandeDao = mem.commandeDao;
                paiementDao = mem.paiementDao;
                livraisonDao = mem.livraisonDao;
                panierDao = mem.panierDao;
                txRunner = mem.txRunner;
            }

            SessionManager session = new SessionManager();
            PasserellePaiement passerelle = new SimulateurPasserellePaiement();
            TransporteurClient transporteur = new SimulateurTransporteur();

            AuthService authService = new AuthService(utilisateurDao, session);
            BoutiqueService boutiqueService = new BoutiqueService(boutiqueDao, offreDao, txRunner, authService);
            CatalogueService catalogueService = new CatalogueService(catalogueDao, offreDao, boutiqueService, txRunner, authService);
            CommandeService commandeService = new CommandeService(offreDao, boutiqueDao, catalogueDao, commandeDao, paiementDao, passerelle, txRunner, authService);
            PaiementService paiementService = new PaiementService(commandeDao, offreDao, paiementDao, boutiqueDao, passerelle, txRunner, authService);
            LivraisonService livraisonService = new LivraisonService(commandeDao, boutiqueDao, livraisonDao, transporteur, txRunner, authService);
            PanierService panierService = new PanierService(panierDao, offreDao, authService);

            // RG-06 : tâche périodique d'expiration des commandes non payées après 15 min
            ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "expiration-commandes");
                t.setDaemon(true);
                return t;
            });
            scheduler.scheduleAtFixedRate(() -> {
                try {
                    commandeService.expirerCommandesNonPayees(LocalDateTime.now());
                } catch (Exception ignored) {
                }
            }, 60, 60, TimeUnit.SECONDS);

            MainFrame frame = new MainFrame(authService, boutiqueService, catalogueService,
                    commandeService, paiementService, livraisonService, session, modeDemo);
            frame.setVisible(true);
        });
    }
}
