package com.placemarche.perf;

import com.placemarche.util.ConnectionPool;
import com.placemarche.util.PasswordHasher;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Random;

/**
 * Programme de peuplement massif par JDBC executeBatch() (Section 7) :
 * 50 vendeurs, 20 000 produits, 50 000 offres et 10 000 commandes.
 */
public class PeuplementBase {
    private static final int NB_VENDEURS = 50;
    private static final int NB_PRODUITS = 20_000;
    private static final int NB_OFFRES = 50_000;
    private static final int NB_COMMANDES = 10_000;
    private static final int TAILLE_LOT = 1_000;

    public static void main(String[] args) throws SQLException {
        ConnectionPool pool = new ConnectionPool();
        long debut = System.currentTimeMillis();
        String hashDefaut = PasswordHasher.hash("Passer123!");
        Random rnd = new Random(42);

        try (Connection conn = pool.emprunter()) {
            conn.setAutoCommit(false);
            try {
                peuplerCategories(conn);
                peuplerVendeursEtBoutiques(conn, hashDefaut);
                peuplerProduits(conn, rnd);
                peuplerOffres(conn, rnd);
                peuplerClientsEtCommandes(conn, hashDefaut, rnd);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
        long duree = System.currentTimeMillis() - debut;
        System.out.println("Peuplement terminé en " + duree + " ms.");
    }

    private static void peuplerCategories(Connection conn) throws SQLException {
        String sql = "INSERT IGNORE INTO categorie (id, parent_id, nom, taux_commission) VALUES (?, NULL, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            String[] noms = {"Informatique", "Téléphonie", "Électroménager", "Mode", "Maison", "Sport", "Beauté", "Livres"};
            for (int i = 0; i < noms.length; i++) {
                ps.setLong(1, 100L + i);
                ps.setString(2, noms[i]);
                ps.setBigDecimal(3, new BigDecimal("0.1000"));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void peuplerVendeursEtBoutiques(Connection conn, String hash) throws SQLException {
        String sqlUser = "INSERT INTO utilisateur (id, nom, email, mot_de_passe_hash, telephone, role) VALUES (?, ?, ?, ?, ?, 'VENDEUR')";
        String sqlBout = "INSERT INTO boutique (id, vendeur_id, nom, description, coordonnees_reversement, statut) VALUES (?, ?, ?, 'Boutique générée', ?, 'VALIDEE')";
        try (PreparedStatement psU = conn.prepareStatement(sqlUser);
             PreparedStatement psB = conn.prepareStatement(sqlBout)) {
            for (int i = 1; i <= NB_VENDEURS; i++) {
                long userId = 10_000L + i;
                psU.setLong(1, userId);
                psU.setString(2, "Vendeur Batch " + i);
                psU.setString(3, "vendeur_batch_" + i + "@placemarche.sn");
                psU.setString(4, hash);
                psU.setString(5, "77100" + String.format("%04d", i));
                psU.addBatch();

                psB.setLong(1, 10_000L + i);
                psB.setLong(2, userId);
                psB.setString(3, "Boutique Batch #" + i);
                psB.setString(4, "WAVE-BATCH-" + i);
                psB.addBatch();
            }
            psU.executeBatch();
            psB.executeBatch();
        }
    }

    private static void peuplerProduits(Connection conn, Random rnd) throws SQLException {
        String[] marques = {"Samsung", "Apple", "Lenovo", "Sony", "HP", "Teranga", "Nike"};
        String[] couleurs = {"Noir", "Blanc", "Bleu", "Rouge", "Gris"};
        String sql = "INSERT INTO produit (id, categorie_id, nom, description, marque, attributs_json) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= NB_PRODUITS; i++) {
                ps.setLong(1, 10_000L + i);
                ps.setLong(2, 100L + rnd.nextInt(8));
                ps.setString(3, "Article catalogue #" + i);
                ps.setString(4, "Description détaillée de l'article " + i + " pour recherche plein texte.");
                ps.setString(5, marques[rnd.nextInt(marques.length)]);
                ps.setString(6, "{\"couleur\":\"" + couleurs[rnd.nextInt(couleurs.length)] + "\"}");
                ps.addBatch();
                if (i % TAILLE_LOT == 0) {
                    ps.executeBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private static void peuplerOffres(Connection conn, Random rnd) throws SQLException {
        String sql = "INSERT IGNORE INTO offre (id, produit_id, boutique_id, prix, etat, stock_physique, stock_reserve, seuil_alerte, active, version) " +
                     "VALUES (?, ?, ?, ?, ?, ?, 0, 5, TRUE, 0)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= NB_OFFRES; i++) {
                long prodId = 10_000L + ((i - 1) % NB_PRODUITS) + 1;
                long boutId = 10_000L + ((i - 1) % NB_VENDEURS) + 1;
                ps.setLong(1, 10_000L + i);
                ps.setLong(2, prodId);
                ps.setLong(3, boutId);
                ps.setBigDecimal(4, BigDecimal.valueOf(2_000 + rnd.nextInt(400_000)));
                ps.setString(5, (i % 5 == 0) ? "OCCASION" : "NEUF");
                ps.setInt(6, 50 + rnd.nextInt(200));
                ps.addBatch();
                if (i % TAILLE_LOT == 0) {
                    ps.executeBatch();
                }
            }
            ps.executeBatch();
        }
    }

    private static void peuplerClientsEtCommandes(Connection conn, String hash, Random rnd) throws SQLException {
        try (PreparedStatement psU = conn.prepareStatement(
                "INSERT IGNORE INTO utilisateur (id, nom, email, mot_de_passe_hash, telephone, role) VALUES (20001, 'Client Charge', 'charge@placemarche.sn', ?, '779999999', 'CLIENT')");
             PreparedStatement psA = conn.prepareStatement(
                "INSERT IGNORE INTO adresse (id, utilisateur_id, libelle, rue, ville, pays, est_par_defaut) VALUES (20001, 20001, 'Domicile', 'Plateau', 'Dakar', 'Sénégal', TRUE)")) {
            psU.setString(1, hash);
            psU.executeUpdate();
            psA.executeUpdate();
        }

        String sqlCmd = "INSERT INTO commande (id, client_id, adresse_livraison_id, reference, montant_total, statut, date_creation, date_expiration) " +
                        "VALUES (?, 20001, 20001, ?, ?, 'PAYEE', ?, ?)";
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        try (PreparedStatement ps = conn.prepareStatement(sqlCmd)) {
            for (int i = 1; i <= NB_COMMANDES; i++) {
                ps.setLong(1, 10_000L + i);
                ps.setString(2, "BATCH-CMD-" + i);
                ps.setBigDecimal(3, BigDecimal.valueOf(10_000 + rnd.nextInt(150_000)));
                ps.setTimestamp(4, now);
                ps.setTimestamp(5, now);
                ps.addBatch();
                if (i % TAILLE_LOT == 0) {
                    ps.executeBatch();
                }
            }
            ps.executeBatch();
        }
    }
}
