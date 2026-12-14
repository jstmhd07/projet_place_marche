package com.placemarche.dao.jdbc;

import com.placemarche.dao.UtilisateurDao;
import com.placemarche.modele.Adresse;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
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

public class UtilisateurDaoJdbc implements UtilisateurDao {
    private final ConnectionPool pool;

    public UtilisateurDaoJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public Utilisateur creer(Utilisateur u) {
        String sql = "INSERT INTO utilisateur (nom, email, mot_de_passe_hash, telephone, role, date_creation) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, u.getNom());
                ps.setString(2, u.getEmail());
                ps.setString(3, u.getMotDePasseHash());
                ps.setString(4, u.getTelephone());
                ps.setString(5, u.getRole().name());
                ps.setTimestamp(6, Timestamp.valueOf(u.getDateCreation()));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        u.setId(keys.getLong(1));
                    }
                }
                return u;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL création utilisateur", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Utilisateur> trouverParEmail(String email) {
        String sql = "SELECT id, nom, email, mot_de_passe_hash, telephone, role, date_creation " +
                     "FROM utilisateur WHERE email = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, email);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapperUtilisateur(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche utilisateur par email", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Utilisateur> trouverParId(Long id) {
        String sql = "SELECT id, nom, email, mot_de_passe_hash, telephone, role, date_creation " +
                     "FROM utilisateur WHERE id = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapperUtilisateur(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche utilisateur par id", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<Adresse> listerAdresses(Long utilisateurId) {
        String sql = "SELECT id, utilisateur_id, libelle, rue, ville, pays, est_par_defaut " +
                     "FROM adresse WHERE utilisateur_id = ? ORDER BY est_par_defaut DESC, id ASC LIMIT 50";
        List<Adresse> resultat = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, utilisateurId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        resultat.add(new Adresse(
                            rs.getLong("id"),
                            rs.getLong("utilisateur_id"),
                            rs.getString("libelle"),
                            rs.getString("rue"),
                            rs.getString("ville"),
                            rs.getString("pays"),
                            rs.getBoolean("est_par_defaut")
                        ));
                    }
                }
            }
            return resultat;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL liste adresses", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Adresse creerAdresse(Adresse a) {
        String sql = "INSERT INTO adresse (utilisateur_id, libelle, rue, ville, pays, est_par_defaut) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, a.getUtilisateurId());
                ps.setString(2, a.getLibelle());
                ps.setString(3, a.getRue());
                ps.setString(4, a.getVille());
                ps.setString(5, a.getPays());
                ps.setBoolean(6, a.isEstParDefaut());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        a.setId(keys.getLong(1));
                    }
                }
                return a;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL création adresse", e);
        } finally {
            pool.restituer(conn);
        }
    }

    private Utilisateur mapperUtilisateur(ResultSet rs) throws SQLException {
        Utilisateur u = new Utilisateur();
        u.setId(rs.getLong("id"));
        u.setNom(rs.getString("nom"));
        u.setEmail(rs.getString("email"));
        u.setMotDePasseHash(rs.getString("mot_de_passe_hash"));
        u.setTelephone(rs.getString("telephone"));
        u.setRole(Role.valueOf(rs.getString("role")));
        Timestamp ts = rs.getTimestamp("date_creation");
        if (ts != null) {
            u.setDateCreation(ts.toLocalDateTime());
        }
        return u;
    }
}
