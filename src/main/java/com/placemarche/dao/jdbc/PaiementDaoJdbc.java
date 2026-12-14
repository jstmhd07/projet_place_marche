package com.placemarche.dao.jdbc;

import com.placemarche.dao.PaiementDao;
import com.placemarche.modele.Paiement;
import com.placemarche.modele.StatutPaiement;
import com.placemarche.util.ConnectionPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Optional;

public class PaiementDaoJdbc implements PaiementDao {
    private final ConnectionPool pool;

    public PaiementDaoJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public Paiement enregistrer(Connection conn, Paiement p) {
        String sql = "INSERT INTO paiement (commande_id, reference_transaction, fournisseur, montant, statut, date_paiement) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, p.getCommandeId());
            ps.setString(2, p.getReferenceTransaction());
            ps.setString(3, p.getFournisseur());
            ps.setBigDecimal(4, p.getMontant());
            ps.setString(5, p.getStatut().name());
            ps.setTimestamp(6, Timestamp.valueOf(p.getDatePaiement()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    p.setId(keys.getLong(1));
                }
            }
            return p;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL enregistrement paiement", e);
        }
    }

    @Override
    public Optional<Paiement> trouverParReferenceTransaction(String referenceTransaction) {
        String sql = "SELECT id, commande_id, reference_transaction, fournisseur, montant, statut, date_paiement " +
                     "FROM paiement WHERE reference_transaction = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, referenceTransaction);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche paiement par référence", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Paiement> trouverParCommandeId(Long commandeId) {
        String sql = "SELECT id, commande_id, reference_transaction, fournisseur, montant, statut, date_paiement " +
                     "FROM paiement WHERE commande_id = ? ORDER BY date_paiement DESC LIMIT 1";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, commandeId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche paiement par commande", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public void mettreAJourStatut(Connection conn, Long paiementId, StatutPaiement statut) {
        String sql = "UPDATE paiement SET statut = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setLong(2, paiementId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL mise à jour paiement", e);
        }
    }

    private Paiement mapper(ResultSet rs) throws SQLException {
        Paiement p = new Paiement();
        p.setId(rs.getLong("id"));
        p.setCommandeId(rs.getLong("commande_id"));
        p.setReferenceTransaction(rs.getString("reference_transaction"));
        p.setFournisseur(rs.getString("fournisseur"));
        p.setMontant(rs.getBigDecimal("montant"));
        p.setStatut(StatutPaiement.valueOf(rs.getString("statut")));
        p.setDatePaiement(rs.getTimestamp("date_paiement").toLocalDateTime());
        return p;
    }
}
