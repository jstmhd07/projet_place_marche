package com.placemarche.dao.jdbc;

import com.placemarche.dao.CommandeDao;
import com.placemarche.modele.Commande;
import com.placemarche.modele.LigneCommande;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutSousCommande;
import com.placemarche.util.ConnectionPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class CommandeDaoJdbc implements CommandeDao {
    private final ConnectionPool pool;

    public CommandeDaoJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public Commande sauvegarderCommande(Connection conn, Commande cmd) {
        String sqlCmd = "INSERT INTO commande (client_id, adresse_livraison_id, reference, montant_total, statut, date_creation, date_expiration) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?)";
        String sqlSc = "INSERT INTO sous_commande (commande_id, boutique_id, numero, sous_total, total_commission, net_vendeur, statut, date_creation) " +
                       "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        String sqlLc = "INSERT INTO ligne_commande (sous_commande_id, offre_id, quantite, prix_unitaire_fige, taux_commission_applique, montant_commission, montant_net_vendeur) " +
                       "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try {
            try (PreparedStatement ps = conn.prepareStatement(sqlCmd, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, cmd.getClientId());
                ps.setLong(2, cmd.getAdresseLivraisonId());
                ps.setString(3, cmd.getReference());
                ps.setBigDecimal(4, cmd.getMontantTotal());
                ps.setString(5, cmd.getStatut().name());
                ps.setTimestamp(6, Timestamp.valueOf(cmd.getDateCreation()));
                ps.setTimestamp(7, Timestamp.valueOf(cmd.getDateExpiration()));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        cmd.setId(keys.getLong(1));
                    }
                }
            }

            for (SousCommande sc : cmd.getSousCommandes()) {
                sc.setCommandeId(cmd.getId());
                try (PreparedStatement ps = conn.prepareStatement(sqlSc, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, sc.getCommandeId());
                    ps.setLong(2, sc.getBoutiqueId());
                    ps.setString(3, sc.getNumero());
                    ps.setBigDecimal(4, sc.getSousTotal());
                    ps.setBigDecimal(5, sc.getTotalCommission());
                    ps.setBigDecimal(6, sc.getNetVendeur());
                    ps.setString(7, sc.getStatut().name());
                    ps.setTimestamp(8, Timestamp.valueOf(sc.getDateCreation()));
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            sc.setId(keys.getLong(1));
                        }
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(sqlLc, Statement.RETURN_GENERATED_KEYS)) {
                    for (LigneCommande lc : sc.getLignes()) {
                        lc.setSousCommandeId(sc.getId());
                        ps.setLong(1, lc.getSousCommandeId());
                        ps.setLong(2, lc.getOffreId());
                        ps.setInt(3, lc.getQuantite());
                        ps.setBigDecimal(4, lc.getPrixUnitaireFige());
                        ps.setBigDecimal(5, lc.getTauxCommissionApplique());
                        ps.setBigDecimal(6, lc.getMontantCommission());
                        ps.setBigDecimal(7, lc.getMontantNetVendeur());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }
            return cmd;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL sauvegarde commande", e);
        }
    }

    /**
     * Charge une commande et ses sous-commandes/lignes par jointure (évite le problème N+1).
     */
    @Override
    public Optional<Commande> trouverCommandeParId(Long id) {
        String sql = "SELECT c.id AS c_id, c.client_id, c.adresse_livraison_id, c.reference, c.montant_total, c.statut AS c_statut, " +
                     "c.date_creation AS c_date, c.date_expiration, " +
                     "sc.id AS sc_id, sc.boutique_id, sc.numero, sc.sous_total, sc.total_commission, sc.net_vendeur, sc.statut AS sc_statut, sc.date_creation AS sc_date, " +
                     "lc.id AS lc_id, lc.offre_id, lc.quantite, lc.prix_unitaire_fige, lc.taux_commission_applique, lc.montant_commission, lc.montant_net_vendeur " +
                     "FROM commande c " +
                     "LEFT JOIN sous_commande sc ON sc.commande_id = c.id " +
                     "LEFT JOIN ligne_commande lc ON lc.sous_commande_id = sc.id " +
                     "WHERE c.id = ? ORDER BY sc.id ASC, lc.id ASC";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    Commande cmd = null;
                    Map<Long, SousCommande> mapSc = new LinkedHashMap<>();
                    while (rs.next()) {
                        if (cmd == null) {
                            cmd = new Commande();
                            cmd.setId(rs.getLong("c_id"));
                            cmd.setClientId(rs.getLong("client_id"));
                            cmd.setAdresseLivraisonId(rs.getLong("adresse_livraison_id"));
                            cmd.setReference(rs.getString("reference"));
                            cmd.setMontantTotal(rs.getBigDecimal("montant_total"));
                            cmd.setStatut(StatutCommande.valueOf(rs.getString("c_statut")));
                            cmd.setDateCreation(rs.getTimestamp("c_date").toLocalDateTime());
                            cmd.setDateExpiration(rs.getTimestamp("date_expiration").toLocalDateTime());
                        }
                        long scId = rs.getLong("sc_id");
                        if (!rs.wasNull()) {
                            SousCommande sc = mapSc.get(scId);
                            if (sc == null) {
                                sc = new SousCommande();
                                sc.setId(scId);
                                sc.setCommandeId(cmd.getId());
                                sc.setBoutiqueId(rs.getLong("boutique_id"));
                                sc.setNumero(rs.getString("numero"));
                                sc.setSousTotal(rs.getBigDecimal("sous_total"));
                                sc.setTotalCommission(rs.getBigDecimal("total_commission"));
                                sc.setNetVendeur(rs.getBigDecimal("net_vendeur"));
                                sc.setStatut(StatutSousCommande.valueOf(rs.getString("sc_statut")));
                                sc.setDateCreation(rs.getTimestamp("sc_date").toLocalDateTime());
                                mapSc.put(scId, sc);
                                cmd.getSousCommandes().add(sc);
                            }
                            long lcId = rs.getLong("lc_id");
                            if (!rs.wasNull()) {
                                LigneCommande lc = new LigneCommande();
                                lc.setId(lcId);
                                lc.setSousCommandeId(scId);
                                lc.setOffreId(rs.getLong("offre_id"));
                                lc.setQuantite(rs.getInt("quantite"));
                                lc.setPrixUnitaireFige(rs.getBigDecimal("prix_unitaire_fige"));
                                lc.setTauxCommissionApplique(rs.getBigDecimal("taux_commission_applique"));
                                lc.setMontantCommission(rs.getBigDecimal("montant_commission"));
                                lc.setMontantNetVendeur(rs.getBigDecimal("montant_net_vendeur"));
                                sc.getLignes().add(lc);
                            }
                        }
                    }
                    return Optional.ofNullable(cmd);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL chargement commande", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<SousCommande> trouverSousCommandeParId(Long id) {
        String sql = "SELECT sc.id AS sc_id, sc.commande_id, sc.boutique_id, sc.numero, sc.sous_total, sc.total_commission, sc.net_vendeur, sc.statut, sc.date_creation, " +
                     "lc.id AS lc_id, lc.offre_id, lc.quantite, lc.prix_unitaire_fige, lc.taux_commission_applique, lc.montant_commission, lc.montant_net_vendeur " +
                     "FROM sous_commande sc LEFT JOIN ligne_commande lc ON lc.sous_commande_id = sc.id WHERE sc.id = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    SousCommande sc = null;
                    while (rs.next()) {
                        if (sc == null) {
                            sc = mapperSousCommande(rs, "sc_id", "statut", "date_creation");
                        }
                        long lcId = rs.getLong("lc_id");
                        if (!rs.wasNull()) {
                            LigneCommande lc = new LigneCommande();
                            lc.setId(lcId);
                            lc.setSousCommandeId(sc.getId());
                            lc.setOffreId(rs.getLong("offre_id"));
                            lc.setQuantite(rs.getInt("quantite"));
                            lc.setPrixUnitaireFige(rs.getBigDecimal("prix_unitaire_fige"));
                            lc.setTauxCommissionApplique(rs.getBigDecimal("taux_commission_applique"));
                            lc.setMontantCommission(rs.getBigDecimal("montant_commission"));
                            lc.setMontantNetVendeur(rs.getBigDecimal("montant_net_vendeur"));
                            sc.getLignes().add(lc);
                        }
                    }
                    return Optional.ofNullable(sc);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche sous-commande", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public void mettreAJourStatutCommande(Connection conn, Long commandeId, StatutCommande statut) {
        String sql = "UPDATE commande SET statut = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setLong(2, commandeId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL mise à jour statut commande", e);
        }
    }

    @Override
    public void mettreAJourStatutSousCommande(Connection conn, Long sousCommandeId, StatutSousCommande statut) {
        String sql = "UPDATE sous_commande SET statut = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setLong(2, sousCommandeId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL mise à jour statut sous-commande", e);
        }
    }

    @Override
    public List<Commande> listerCommandesExpirables(LocalDateTime maintenant) {
        String sql = "SELECT id FROM commande WHERE statut = 'EN_ATTENTE' AND date_expiration < ? LIMIT 50";
        List<Commande> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setTimestamp(1, Timestamp.valueOf(maintenant));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        trouverCommandeParId(rs.getLong("id")).ifPresent(liste::add);
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL commandes expirables", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<Commande> listerParClient(Long clientId, int limite, int offset) {
        int lim = Math.min(Math.max(1, limite), 50);
        String sql = "SELECT id FROM commande WHERE client_id = ? ORDER BY date_creation DESC LIMIT ? OFFSET ?";
        List<Commande> commandes = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, clientId);
                ps.setInt(2, lim);
                ps.setInt(3, Math.max(0, offset));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        trouverCommandeParId(rs.getLong("id")).ifPresent(commandes::add);
                    }
                }
            }
            return commandes;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL historique commandes", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<SousCommande> listerSousCommandesParBoutique(Long boutiqueId, int limite, int offset) {
        int lim = Math.min(Math.max(1, limite), 50);
        String sql = "SELECT id, commande_id, boutique_id, numero, sous_total, total_commission, net_vendeur, statut, date_creation " +
                     "FROM sous_commande WHERE boutique_id = ? ORDER BY date_creation DESC LIMIT ? OFFSET ?";
        List<SousCommande> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, boutiqueId);
                ps.setInt(2, lim);
                ps.setInt(3, Math.max(0, offset));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        liste.add(mapperSousCommande(rs, "id", "statut", "date_creation"));
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL sous-commandes boutique", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<SousCommande> listerSousCommandesPayeesParBoutique(Long boutiqueId, LocalDateTime debut, LocalDateTime fin) {
        String sql = "SELECT id, commande_id, boutique_id, numero, sous_total, total_commission, net_vendeur, statut, date_creation " +
                     "FROM sous_commande WHERE boutique_id = ? AND statut IN ('PAYEE', 'EN_PREPARATION', 'EXPEDIEE', 'LIVREE') " +
                     "AND date_creation BETWEEN ? AND ? ORDER BY date_creation DESC";
        List<SousCommande> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, boutiqueId);
                ps.setTimestamp(2, Timestamp.valueOf(debut));
                ps.setTimestamp(3, Timestamp.valueOf(fin));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        liste.add(mapperSousCommande(rs, "id", "statut", "date_creation"));
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL relevé vendeur", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<SousCommande> listerToutesSousCommandes(int limite, int offset) {
        int lim = Math.min(Math.max(1, limite), 50);
        String sql = "SELECT id, commande_id, boutique_id, numero, sous_total, total_commission, net_vendeur, statut, date_creation " +
                     "FROM sous_commande ORDER BY date_creation DESC LIMIT ? OFFSET ?";
        List<SousCommande> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, lim);
                ps.setInt(2, Math.max(0, offset));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        liste.add(mapperSousCommande(rs, "id", "statut", "date_creation"));
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL liste sous-commandes", e);
        } finally {
            pool.restituer(conn);
        }
    }

    private SousCommande mapperSousCommande(ResultSet rs, String colId, String colStatut, String colDate) throws SQLException {
        SousCommande sc = new SousCommande();
        sc.setId(rs.getLong(colId));
        sc.setCommandeId(rs.getLong("commande_id"));
        sc.setBoutiqueId(rs.getLong("boutique_id"));
        sc.setNumero(rs.getString("numero"));
        sc.setSousTotal(rs.getBigDecimal("sous_total"));
        sc.setTotalCommission(rs.getBigDecimal("total_commission"));
        sc.setNetVendeur(rs.getBigDecimal("net_vendeur"));
        sc.setStatut(StatutSousCommande.valueOf(rs.getString(colStatut)));
        sc.setDateCreation(rs.getTimestamp(colDate).toLocalDateTime());
        return sc;
    }
}
