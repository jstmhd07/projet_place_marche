package com.placemarche.dao.jdbc;

import com.placemarche.dao.PanierDao;
import com.placemarche.modele.PanierItem;
import com.placemarche.util.ConnectionPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class PanierDaoJdbc implements PanierDao {
    private final ConnectionPool pool;

    public PanierDaoJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public List<PanierItem> listerParClient(Long clientId) {
        String sql = "SELECT id, client_id, offre_id, quantite, date_ajout " +
                     "FROM panier_item WHERE client_id = ? ORDER BY date_ajout ASC LIMIT 50";
        List<PanierItem> items = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, clientId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PanierItem item = new PanierItem();
                        item.setId(rs.getLong("id"));
                        item.setClientId(rs.getLong("client_id"));
                        item.setOffreId(rs.getLong("offre_id"));
                        item.setQuantite(rs.getInt("quantite"));
                        item.setDateAjout(rs.getTimestamp("date_ajout").toLocalDateTime());
                        items.add(item);
                    }
                }
            }
            return items;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL lecture panier", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public void sauvegarderOuMettreAJour(Long clientId, Long offreId, int quantite) {
        String sql = "INSERT INTO panier_item (client_id, offre_id, quantite, date_ajout) " +
                     "VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE quantite = VALUES(quantite)";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, clientId);
                ps.setLong(2, offreId);
                ps.setInt(3, quantite);
                ps.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL sauvegarde ligne panier", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public void supprimerLigne(Long clientId, Long offreId) {
        String sql = "DELETE FROM panier_item WHERE client_id = ? AND offre_id = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, clientId);
                ps.setLong(2, offreId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL suppression ligne panier", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public void vider(Connection conn, Long clientId) {
        String sql = "DELETE FROM panier_item WHERE client_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, clientId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL vidage panier", e);
        }
    }
}
