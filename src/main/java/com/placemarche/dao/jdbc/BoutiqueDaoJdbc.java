package com.placemarche.dao.jdbc;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.util.ConnectionPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class BoutiqueDaoJdbc implements BoutiqueDao {
    private final ConnectionPool pool;

    public BoutiqueDaoJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public Boutique creer(Boutique b) {
        String sql = "INSERT INTO boutique (vendeur_id, nom, description, coordonnees_reversement, taux_commission, statut, date_creation) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, b.getVendeurId());
                ps.setString(2, b.getNom());
                ps.setString(3, b.getDescription());
                ps.setString(4, b.getCoordonneesReversement());
                ps.setBigDecimal(5, b.getTauxCommission());
                ps.setString(6, b.getStatut().name());
                ps.setTimestamp(7, Timestamp.valueOf(b.getDateCreation()));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        b.setId(keys.getLong(1));
                    }
                }
                return b;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL création boutique", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Boutique> trouverParId(Long id) {
        String sql = "SELECT id, vendeur_id, nom, description, coordonnees_reversement, taux_commission, statut, date_creation " +
                     "FROM boutique WHERE id = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche boutique", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Boutique> trouverParVendeurId(Long vendeurId) {
        String sql = "SELECT id, vendeur_id, nom, description, coordonnees_reversement, taux_commission, statut, date_creation " +
                     "FROM boutique WHERE vendeur_id = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, vendeurId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche boutique par vendeur", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<Boutique> listerToutes(int limite, int offset) {
        int lim = Math.min(Math.max(1, limite), 50);
        String sql = "SELECT id, vendeur_id, nom, description, coordonnees_reversement, taux_commission, statut, date_creation " +
                     "FROM boutique ORDER BY date_creation DESC LIMIT ? OFFSET ?";
        List<Boutique> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, lim);
                ps.setInt(2, Math.max(0, offset));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        liste.add(mapper(rs));
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL liste boutiques", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public void mettreAJourStatut(Connection conn, Long boutiqueId, StatutBoutique statut) {
        String sql = "UPDATE boutique SET statut = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setLong(2, boutiqueId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL mise à jour statut boutique", e);
        }
    }

    private Boutique mapper(ResultSet rs) throws SQLException {
        Boutique b = new Boutique();
        b.setId(rs.getLong("id"));
        b.setVendeurId(rs.getLong("vendeur_id"));
        b.setNom(rs.getString("nom"));
        b.setDescription(rs.getString("description"));
        b.setCoordonneesReversement(rs.getString("coordonnees_reversement"));
        b.setTauxCommission(rs.getBigDecimal("taux_commission"));
        b.setStatut(StatutBoutique.valueOf(rs.getString("statut")));
        Timestamp ts = rs.getTimestamp("date_creation");
        if (ts != null) {
            b.setDateCreation(ts.toLocalDateTime());
        }
        return b;
    }
}
