package com.placemarche.dao.jdbc;

import com.placemarche.dao.CatalogueDao;
import com.placemarche.modele.Categorie;
import com.placemarche.modele.Produit;
import com.placemarche.util.ConnectionPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CatalogueDaoJdbc implements CatalogueDao {
    private final ConnectionPool pool;

    public CatalogueDaoJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public List<Categorie> listerCategories() {
        String sql = "SELECT id, parent_id, nom, taux_commission FROM categorie ORDER BY nom ASC LIMIT 50";
        List<Categorie> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long parent = rs.getLong("parent_id");
                    Long parentId = rs.wasNull() ? null : parent;
                    liste.add(new Categorie(
                        rs.getLong("id"),
                        parentId,
                        rs.getString("nom"),
                        rs.getBigDecimal("taux_commission")
                    ));
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL liste catégories", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Categorie creerCategorie(Categorie c) {
        String sql = "INSERT INTO categorie (parent_id, nom, taux_commission) VALUES (?, ?, ?)";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                if (c.getParentId() == null) {
                    ps.setNull(1, Types.BIGINT);
                } else {
                    ps.setLong(1, c.getParentId());
                }
                ps.setString(2, c.getNom());
                ps.setBigDecimal(3, c.getTauxCommission());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        c.setId(keys.getLong(1));
                    }
                }
                return c;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL création catégorie", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Categorie> trouverCategorieParId(Long id) {
        String sql = "SELECT id, parent_id, nom, taux_commission FROM categorie WHERE id = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        long parent = rs.getLong("parent_id");
                        Long parentId = rs.wasNull() ? null : parent;
                        return Optional.of(new Categorie(
                            rs.getLong("id"),
                            parentId,
                            rs.getString("nom"),
                            rs.getBigDecimal("taux_commission")
                        ));
                    }
                    return Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche catégorie", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Produit creerProduit(Produit p) {
        String sql = "INSERT INTO produit (categorie_id, nom, description, marque, attributs_json, date_creation) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, p.getCategorieId());
                ps.setString(2, p.getNom());
                ps.setString(3, p.getDescription());
                ps.setString(4, p.getMarque());
                if (p.getAttributsJson() == null || p.getAttributsJson().isBlank()) {
                    ps.setNull(5, Types.VARCHAR);
                } else {
                    ps.setString(5, p.getAttributsJson());
                }
                ps.setTimestamp(6, Timestamp.valueOf(p.getDateCreation()));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        p.setId(keys.getLong(1));
                    }
                }
                return p;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL création produit", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Produit> trouverProduitParId(Long id) {
        String sql = "SELECT p.id, p.categorie_id, c.nom AS cat_nom, p.nom, p.description, p.marque, p.attributs_json, p.date_creation " +
                     "FROM produit p JOIN categorie c ON p.categorie_id = c.id WHERE p.id = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapperProduit(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche produit", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<Produit> listerProduits(String motCle, Long categorieId, int limite, int offset) {
        int lim = Math.min(Math.max(1, limite), 50);
        StringBuilder sb = new StringBuilder(
            "SELECT p.id, p.categorie_id, c.nom AS cat_nom, p.nom, p.description, p.marque, p.attributs_json, p.date_creation " +
            "FROM produit p JOIN categorie c ON p.categorie_id = c.id WHERE 1=1 "
        );
        List<Object> params = new ArrayList<>();
        if (motCle != null && !motCle.isBlank()) {
            sb.append("AND (p.nom LIKE ? OR p.description LIKE ? OR p.marque LIKE ?) ");
            String motif = "%" + motCle.trim() + "%";
            params.add(motif);
            params.add(motif);
            params.add(motif);
        }
        if (categorieId != null) {
            sb.append("AND p.categorie_id = ? ");
            params.add(categorieId);
        }
        sb.append("ORDER BY p.date_creation DESC LIMIT ? OFFSET ?");
        params.add(lim);
        params.add(Math.max(0, offset));

        List<Produit> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sb.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        liste.add(mapperProduit(rs));
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL liste produits", e);
        } finally {
            pool.restituer(conn);
        }
    }

    private Produit mapperProduit(ResultSet rs) throws SQLException {
        Produit p = new Produit();
        p.setId(rs.getLong("id"));
        p.setCategorieId(rs.getLong("categorie_id"));
        p.setCategorieNom(rs.getString("cat_nom"));
        p.setNom(rs.getString("nom"));
        p.setDescription(rs.getString("description"));
        p.setMarque(rs.getString("marque"));
        p.setAttributsJson(rs.getString("attributs_json"));
        Timestamp ts = rs.getTimestamp("date_creation");
        if (ts != null) {
            p.setDateCreation(ts.toLocalDateTime());
        }
        return p;
    }
}
