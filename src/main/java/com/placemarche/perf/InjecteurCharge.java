package com.placemarche.perf;

import com.placemarche.dao.jdbc.BoutiqueDaoJdbc;
import com.placemarche.dao.jdbc.CatalogueDaoJdbc;
import com.placemarche.dao.jdbc.CommandeDaoJdbc;
import com.placemarche.dao.jdbc.JdbcTransactionRunner;
import com.placemarche.dao.jdbc.OffreDaoJdbc;
import com.placemarche.dao.jdbc.UtilisateurDaoJdbc;
import com.placemarche.modele.PanierItem;
import com.placemarche.modele.RechercheFacettes;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.AuthService;
import com.placemarche.service.BoutiqueService;
import com.placemarche.service.CatalogueService;
import com.placemarche.service.CommandeService;
import com.placemarche.util.ConnectionPool;
import com.placemarche.util.SessionManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Injecteur de charge multi-thread (Section 7) :
 * 100 threads appelant directement la couche service (70% facettes, 20% fiche produit, 10% commandes)
 * avec calcul du p95 via System.nanoTime() et du taux d'erreur.
 */
public class InjecteurCharge {
    public static void main(String[] args) throws InterruptedException {
        int nbThreads = args.length > 0 ? Integer.parseInt(args[0]) : 100;
        int dureeSecondes = args.length > 1 ? Integer.parseInt(args[1]) : 300; // 5 minutes par défaut

        ConnectionPool pool = new ConnectionPool();
        UtilisateurDaoJdbc uDao = new UtilisateurDaoJdbc(pool);
        BoutiqueDaoJdbc bDao = new BoutiqueDaoJdbc(pool);
        CatalogueDaoJdbc catDao = new CatalogueDaoJdbc(pool);
        OffreDaoJdbc oDao = new OffreDaoJdbc(pool);
        CommandeDaoJdbc cmdDao = new CommandeDaoJdbc(pool);
        JdbcTransactionRunner tx = new JdbcTransactionRunner(pool);

        SessionManager session = new SessionManager();
        Utilisateur client = new Utilisateur(20001L, "Client Charge", "charge@placemarche.sn", "", "", Role.CLIENT);
        session.connecter(client);

        AuthService authService = new AuthService(uDao, session);
        BoutiqueService boutiqueService = new BoutiqueService(bDao, oDao, tx, authService);
        CatalogueService catalogueService = new CatalogueService(catDao, oDao, boutiqueService, tx, authService);
        CommandeService commandeService = new CommandeService(oDao, bDao, catDao, cmdDao, tx, authService);

        List<Long> latencesFacettesNs = Collections.synchronizedList(new ArrayList<>());
        List<Long> latencesProduitNs = Collections.synchronizedList(new ArrayList<>());
        AtomicLong totalRequetes = new AtomicLong();
        AtomicLong totalErreurs = new AtomicLong();

        long finMs = System.currentTimeMillis() + dureeSecondes * 1000L;
        ExecutorService executor = Executors.newFixedThreadPool(nbThreads);

        for (int t = 0; t < nbThreads; t++) {
            final int tid = t;
            executor.submit(() -> {
                Random rnd = new Random(tid);
                while (System.currentTimeMillis() < finMs) {
                    int tirage = rnd.nextInt(100);
                    totalRequetes.incrementAndGet();
                    long t0 = System.nanoTime();
                    try {
                        if (tirage < 70) {
                            RechercheFacettes.Critere c = new RechercheFacettes.Critere();
                            c.setMotCle("Article");
                            c.setPage(rnd.nextInt(10));
                            c.setTaillePage(20);
                            catalogueService.rechercherAvecFacettes(c);
                            latencesFacettesNs.add(System.nanoTime() - t0);
                        } else if (tirage < 90) {
                            long prodId = 10_001L + rnd.nextInt(1000);
                            catalogueService.trouverProduit(prodId);
                            latencesProduitNs.add(System.nanoTime() - t0);
                        } else {
                            long offreId = 10_001L + rnd.nextInt(1000);
                            commandeService.passerCommande(20001L, List.of(new PanierItem(20001L, offreId, 1)));
                        }
                    } catch (Exception e) {
                        totalErreurs.incrementAndGet();
                    }
                }
            });
        }

        executor.shutdown();
        executor.awaitTermination(dureeSecondes + 30L, TimeUnit.SECONDS);

        double tauxErreur = totalRequetes.get() == 0 ? 0.0 : (totalErreurs.get() * 100.0) / totalRequetes.get();
        System.out.printf("Requêtes totales : %d | Erreurs : %d (%.2f%%)%n", totalRequetes.get(), totalErreurs.get(), tauxErreur);
        System.out.printf("p95 recherche à facettes : %.2f ms%n", calculerP95Ms(latencesFacettesNs));
        System.out.printf("p95 fiche produit : %.2f ms%n", calculerP95Ms(latencesProduitNs));
    }

    private static double calculerP95Ms(List<Long> nsList) {
        if (nsList.isEmpty()) return 0.0;
        List<Long> copie = new ArrayList<>(nsList);
        Collections.sort(copie);
        int idx = Math.min(copie.size() - 1, (int) Math.ceil(copie.size() * 0.95) - 1);
        return copie.get(idx) / 1_000_000.0;
    }
}
