package com.placemarche.dao.jdbc;

import com.placemarche.dao.LivraisonDao;
import com.placemarche.modele.Avis;
import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.StatutExpedition;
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

public class LivraisonDaoJdbc implements LivraisonDao {
    private final ConnectionPool pool;

    public LivraisonDaoJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public Expedition creerExpedition(Connection conn, Expedition e) {
        String sql = "INSERT INTO expedition (sous_commande_id, transporteur, numero_suivi, statut_actuel, date_creation) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, e.getSousCommandeId());
            ps.setString(2, e.getTransporteur());
            ps.setString(3, e.getNumeroSuivi());
            ps.setString(4, e.getStatutActuel().name());
            ps.setTimestamp(5, Timestamp.valueOf(e.getDateCreation()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    e.setId(keys.getLong(1));
                }
            }
            return e;
        } catch (SQLException ex) {
            throw new IllegalStateException("Erreur SQL création expédition", ex);
        }
    }

    @Override
    public void ajouterEvenement(Connection conn, EvenementSuivi evt) {
        String sql = "INSERT INTO evenement_suivi (expedition_id, statut, lieu, commentaire, date_evenement) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, evt.getExpeditionId());
            ps.setString(2, evt.getStatut().name());
            ps.setString(3, evt.getLieu());
            ps.setString(4, evt.getCommentaire());
            ps.setTimestamp(5, Timestamp.valueOf(evt.getDateEvenement()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    evt.setId(keys.getLong(1));
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Erreur SQL ajout événement suivi", ex);
        }
    }

    @Override
    public void mettreAJourStatutExpedition(Connection conn, Long expeditionId, StatutExpedition statut) {
        String sql = "UPDATE expedition SET statut_actuel = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setLong(2, expeditionId);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Erreur SQL mise à jour expédition", ex);
        }
    }

    @Override
    public Optional<Expedition> trouverExpeditionParSousCommande(Long sousCommandeId) {
        String sqlExp = "SELECT id, sous_commande_id, transporteur, numero_suivi, statut_actuel, date_creation " +
                        "FROM expedition WHERE sous_commande_id = ?";
        String sqlEvt = "SELECT id, expedition_id, statut, lieu, commentaire, date_evenement " +
                        "FROM evenement_suivi WHERE expedition_id = ? ORDER BY date_evenement ASC, id ASC";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            Expedition exp = null;
            try (PreparedStatement ps = conn.prepareStatement(sqlExp)) {
                ps.setLong(1, sousCommandeId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        exp = new Expedition();
                        exp.setId(rs.getLong("id"));
                        exp.setSousCommandeId(rs.getLong("sous_commande_id"));
                        exp.setTransporteur(rs.getString("transporteur"));
                        exp.setNumeroSuivi(rs.getString("numero_suivi"));
                        exp.setStatutActuel(StatutExpedition.valueOf(rs.getString("statut_actuel")));
                        exp.setDateCreation(rs.getTimestamp("date_creation").toLocalDateTime());
                    }
                }
            }
            if (exp == null) {
                return Optional.empty();
            }
            try (PreparedStatement ps = conn.prepareStatement(sqlEvt)) {
                ps.setLong(1, exp.getId());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        EvenementSuivi evt = new EvenementSuivi();
                        evt.setId(rs.getLong("id"));
                        evt.setExpeditionId(rs.getLong("expedition_id"));
                        evt.setStatut(StatutExpedition.valueOf(rs.getString("statut")));
                        evt.setLieu(rs.getString("lieu"));
                        evt.setCommentaire(rs.getString("commentaire"));
                        evt.setDateEvenement(rs.getTimestamp("date_evenement").toLocalDateTime());
                        exp.getEvenements().add(evt);
                    }
                }
            }
            return Optional.of(exp);
        } catch (SQLException ex) {
            throw new IllegalStateException("Erreur SQL recherche expédition", ex);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Avis creerAvis(Avis avis) {
        String sql = "INSERT INTO avis (client_id, offre_id, ligne_commande_id, note, commentaire, date_avis) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, avis.getClientId());
                ps.setLong(2, avis.getOffreId());
                ps.setLong(3, avis.getLigneCommandeId());
                ps.setInt(4, avis.getNote());
                ps.setString(5, avis.getCommentaire());
                ps.setTimestamp(6, Timestamp.valueOf(avis.getDateAvis()));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        avis.setId(keys.getLong(1));
                    }
                }
                return avis;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Erreur SQL création avis", ex);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public boolean existeAvisPourLigne(Long ligneCommandeId) {
        String sql = "SELECT 1 FROM avis WHERE ligne_commande_id = ? LIMIT 1";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, ligneCommandeId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Erreur SQL vérification avis", ex);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<Avis> listerAvisOffre(Long offreId, int limite, int offset) {
        int lim = Math.min(Math.max(1, limite), 50);
        String sql = "SELECT id, client_id, offre_id, ligne_commande_id, note, commentaire, date_avis " +
                     "FROM avis WHERE offre_id = ? ORDER BY date_avis DESC LIMIT ? OFFSET ?";
        List<Avis> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, offreId);
                ps.setInt(2, lim);
                ps.setInt(3, Math.max(0, offset));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Avis a = new Avis();
                        a.setId(rs.getLong("id"));
                        a.setClientId(rs.getLong("client_id"));
                        a.setOffreId(rs.getLong("offre_id"));
                        a.setLigneCommandeId(rs.getLong("ligne_commande_id"));
                        a.setNote(rs.getInt("note"));
                        a.setCommentaire(rs.getString("commentaire"));
                        a.setDateAvis(rs.getTimestamp("date_avis").toLocalDateTime());
                        liste.add(a);
                    }
                }
            }
            return liste;
        } catch (SQLException ex) {
            throw new IllegalStateException("Erreur SQL liste avis", ex);
        } finally {
            pool.restituer(conn);
        }
    }
}
