package com.placemarche.dao.jdbc;

import com.placemarche.dao.OffreDao;
import com.placemarche.modele.EtatProduit;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.RechercheFacettes;
import com.placemarche.modele.TypeMouvementStock;
import com.placemarche.util.ConnectionPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class OffreDaoJdbc implements OffreDao {
    private static final String SELECT_BASE =
        "SELECT o.id, o.produit_id, o.boutique_id, p.categorie_id, c.nom AS categorie_nom, " +
        "p.nom AS produit_nom, p.marque AS produit_marque, b.nom AS boutique_nom, " +
        "COALESCE((SELECT AVG(av.note) FROM avis av WHERE av.offre_id = o.id), 0) AS note_moyenne, " +
        "o.prix, o.etat, o.stock_physique, o.stock_reserve, o.seuil_alerte, " +
        "o.active, o.version, o.date_creation " +
        "FROM offre o " +
        "JOIN produit p ON o.produit_id = p.id " +
        "JOIN categorie c ON p.categorie_id = c.id " +
        "JOIN boutique b ON o.boutique_id = b.id ";

    private final ConnectionPool pool;

    public OffreDaoJdbc(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public Offre creer(Offre o) {
        String sql = "INSERT INTO offre (produit_id, boutique_id, prix, etat, stock_physique, stock_reserve, seuil_alerte, active, version, date_creation) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, o.getProduitId());
                ps.setLong(2, o.getBoutiqueId());
                ps.setBigDecimal(3, o.getPrix());
                ps.setString(4, o.getEtat().name());
                ps.setInt(5, o.getStockPhysique());
                ps.setInt(6, o.getStockReserve());
                ps.setInt(7, o.getSeuilAlerte());
                ps.setBoolean(8, o.isActive());
                ps.setInt(9, o.getVersion());
                ps.setTimestamp(10, Timestamp.valueOf(o.getDateCreation()));
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        o.setId(keys.getLong(1));
                    }
                }
                return o;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL création offre", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Offre> trouverParId(Long id) {
        String sql = SELECT_BASE + "WHERE o.id = ?";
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
            throw new IllegalStateException("Erreur SQL recherche offre", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public Optional<Offre> trouverParBoutiqueProduitEtat(Long boutiqueId, Long produitId, EtatProduit etat) {
        String sql = SELECT_BASE + "WHERE o.boutique_id = ? AND o.produit_id = ? AND o.etat = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, boutiqueId);
                ps.setLong(2, produitId);
                ps.setString(3, etat.name());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapper(rs)) : Optional.empty();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL unicité offre", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<Offre> listerOffresActives(String recherche, Long categorieId, int limite, int offset) {
        RechercheFacettes.Critere c = new RechercheFacettes.Critere();
        c.setMotCle(recherche);
        c.setCategorieId(categorieId);
        c.setTaillePage(limite);
        c.setPage(Math.max(0, offset / Math.max(1, limite)));
        c.setTri(RechercheFacettes.Tri.PRIX_CROISSANT);
        return rechercherAvecFacettes(c).getOffres();
    }

    @Override
    public RechercheFacettes.Resultat rechercherAvecFacettes(RechercheFacettes.Critere critere) {
        StringBuilder where = new StringBuilder("WHERE o.active = TRUE AND b.statut = 'VALIDEE' ");
        List<Object> params = new ArrayList<>();
        construireClauseFiltres(critere, where, params);

        boolean rechercheTextuelle = critere.getMotCle() != null && !critere.getMotCle().isBlank();
        String orderBy = switch (critere.getTri()) {
            case PRIX_CROISSANT -> "ORDER BY o.prix ASC, o.id DESC ";
            case PRIX_DECROISSANT -> "ORDER BY o.prix DESC, o.id DESC ";
            case NOUVEAUTE -> "ORDER BY o.date_creation DESC, o.id DESC ";
            case PERTINENCE -> rechercheTextuelle
                    ? "ORDER BY MATCH(p.nom, p.description) AGAINST (? IN NATURAL LANGUAGE MODE) DESC, "
                      + "(o.stock_physique - o.stock_reserve) DESC, o.prix ASC "
                    : "ORDER BY (o.stock_physique - o.stock_reserve) DESC, o.prix ASC ";
        };

        int lim = critere.getTaillePage();
        int off = critere.getPage() * lim;

        String sqlData = SELECT_BASE + where + orderBy + "LIMIT ? OFFSET ?";
        String sqlCount = "SELECT COUNT(*) FROM offre o JOIN produit p ON o.produit_id = p.id " +
                          "JOIN categorie c ON p.categorie_id = c.id JOIN boutique b ON o.boutique_id = b.id " + where;

        RechercheFacettes.Resultat res = new RechercheFacettes.Resultat();
        List<Offre> offres = new ArrayList<>();

        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sqlData)) {
                int idx = 1;
                for (Object param : params) {
                    ps.setObject(idx++, param);
                }
                if (critere.getTri() == RechercheFacettes.Tri.PERTINENCE && rechercheTextuelle) {
                    ps.setString(idx++, critere.getMotCle().trim());
                }
                ps.setInt(idx++, lim);
                ps.setInt(idx, off);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        offres.add(mapper(rs));
                    }
                }
            }
            res.setOffres(offres);

            try (PreparedStatement ps = conn.prepareStatement(sqlCount)) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        res.setTotalResultats(rs.getLong(1));
                    }
                }
            }

            res.setFacetteCategories(compterFacette(conn, "c.nom", where.toString(), params));
            res.setFacetteMarques(compterFacette(conn, "COALESCE(NULLIF(p.marque, ''), 'Sans marque')", where.toString(), params));
            res.setFacetteBoutiques(compterFacette(conn, "b.nom", where.toString(), params));
            res.setFacetteEtats(compterFacette(conn, "o.etat", where.toString(), params));
            return res;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL recherche à facettes", e);
        } finally {
            pool.restituer(conn);
        }
    }

    private void construireClauseFiltres(RechercheFacettes.Critere c, StringBuilder where, List<Object> params) {
        if (c.getMotCle() != null && !c.getMotCle().isBlank()) {
            where.append("AND MATCH(p.nom, p.description) AGAINST (? IN NATURAL LANGUAGE MODE) ");
            params.add(c.getMotCle().trim());
        }
        if (c.getCategorieId() != null) {
            where.append("AND p.categorie_id = ? ");
            params.add(c.getCategorieId());
        }
        if (c.getPrixMin() != null) {
            where.append("AND o.prix >= ? ");
            params.add(c.getPrixMin());
        }
        if (c.getPrixMax() != null) {
            where.append("AND o.prix <= ? ");
            params.add(c.getPrixMax());
        }
        if (c.getBoutiqueId() != null) {
            where.append("AND o.boutique_id = ? ");
            params.add(c.getBoutiqueId());
        }
        if (c.getMarque() != null && !c.getMarque().isBlank()) {
            where.append("AND p.marque = ? ");
            params.add(c.getMarque().trim());
        }
        if (c.getEtat() != null) {
            where.append("AND o.etat = ? ");
            params.add(c.getEtat().name());
        }
        if (c.getAttributFiltre() != null && !c.getAttributFiltre().isBlank()) {
            where.append("AND CAST(p.attributs_json AS CHAR) LIKE ? ");
            params.add("%" + c.getAttributFiltre().trim() + "%");
        }
        if (c.isUniquementDisponibles()) {
            where.append("AND (o.stock_physique - o.stock_reserve) > 0 ");
        }
        if (c.getNoteMinimale() != null && c.getNoteMinimale() > 0) {
            where.append("AND COALESCE((SELECT AVG(av.note) FROM avis av WHERE av.offre_id = o.id), 0) >= ? ");
            params.add(c.getNoteMinimale());
        }
    }

    private Map<String, Long> compterFacette(Connection conn, String colonne, String where, List<Object> params) throws SQLException {
        String sql = "SELECT " + colonne + " AS val, COUNT(*) AS nb " +
                     "FROM offre o JOIN produit p ON o.produit_id = p.id " +
                     "JOIN categorie c ON p.categorie_id = c.id JOIN boutique b ON o.boutique_id = b.id " +
                     where + "GROUP BY " + colonne + " ORDER BY nb DESC LIMIT 20";
        Map<String, Long> facette = new LinkedHashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    facette.put(rs.getString("val"), rs.getLong("nb"));
                }
            }
        }
        return facette;
    }

    /**
     * Pagination par curseur (keyset) sur les offres actives (Section 7).
     */
    @Override
    public List<Offre> listerOffresParCurseur(Long dernierId, int limite) {
        int lim = Math.min(Math.max(1, limite), 50);
        long curseur = dernierId == null ? 0L : Math.max(0L, dernierId);
        String sql = SELECT_BASE + "WHERE o.active = TRUE AND b.statut = 'VALIDEE' AND o.id > ? ORDER BY o.id ASC LIMIT ?";
        List<Offre> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, curseur);
                ps.setInt(2, lim);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        liste.add(mapper(rs));
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL pagination par curseur", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public List<Offre> listerParBoutique(Long boutiqueId, int limite, int offset) {
        int lim = Math.min(Math.max(1, limite), 50);
        String sql = SELECT_BASE + "WHERE o.boutique_id = ? ORDER BY o.id DESC LIMIT ? OFFSET ?";
        List<Offre> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, boutiqueId);
                ps.setInt(2, lim);
                ps.setInt(3, Math.max(0, offset));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        liste.add(mapper(rs));
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL offres boutique", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public void desactiverOffresBoutique(Connection conn, Long boutiqueId) {
        String sql = "UPDATE offre SET active = FALSE WHERE boutique_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, boutiqueId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL désactivation offres boutique", e);
        }
    }

    @Override
    public void mettreAJourActive(Long offreId, boolean active) {
        String sql = "UPDATE offre SET active = ? WHERE id = ?";
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setBoolean(1, active);
                ps.setLong(2, offreId);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL activation offre", e);
        } finally {
            pool.restituer(conn);
        }
    }

    @Override
    public void ajusterStockPhysique(Connection conn, Long offreId, int deltaPhysique) {
        String sql = "UPDATE offre SET stock_physique = stock_physique + ?, version = version + 1 " +
                     "WHERE id = ? AND (stock_physique + ? - stock_reserve) >= 0";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, deltaPhysique);
            ps.setLong(2, offreId);
            ps.setInt(3, deltaPhysique);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException("Stock insuffisant pour cet ajustement.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL ajustement stock", e);
        }
    }

    @Override
    public boolean reserverStockOptimiste(Connection conn, Long offreId, int quantite, int versionAttendue) {
        String sql = "UPDATE offre SET stock_reserve = stock_reserve + ?, version = version + 1 " +
                     "WHERE id = ? AND version = ? AND active = TRUE AND (stock_physique - stock_reserve) >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantite);
            ps.setLong(2, offreId);
            ps.setInt(3, versionAttendue);
            ps.setInt(4, quantite);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL réservation optimiste", e);
        }
    }

    @Override
    public void decrementerStockDefinitif(Connection conn, Long offreId, int quantite) {
        String sql = "UPDATE offre SET stock_physique = stock_physique - ?, stock_reserve = stock_reserve - ?, version = version + 1 " +
                     "WHERE id = ? AND stock_reserve >= ? AND stock_physique >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantite);
            ps.setInt(2, quantite);
            ps.setLong(3, offreId);
            ps.setInt(4, quantite);
            ps.setInt(5, quantite);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException("Impossible de décrémenter définitivement le stock.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL décrémentation définitive stock", e);
        }
    }

    @Override
    public void libererStockReserve(Connection conn, Long offreId, int quantite) {
        String sql = "UPDATE offre SET stock_reserve = stock_reserve - ?, version = version + 1 " +
                     "WHERE id = ? AND stock_reserve >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantite);
            ps.setLong(2, offreId);
            ps.setInt(3, quantite);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL libération stock réservé", e);
        }
    }

    @Override
    public void enregistrerMouvement(Connection conn, MouvementStock m) {
        String sql = "INSERT INTO mouvement_stock (offre_id, type_mouvement, quantite, motif, date_mouvement) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, m.getOffreId());
            ps.setString(2, m.getType().name());
            ps.setInt(3, m.getQuantite());
            ps.setString(4, m.getMotif());
            ps.setTimestamp(5, Timestamp.valueOf(m.getDateMouvement()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    m.setId(keys.getLong(1));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL mouvement stock", e);
        }
    }

    @Override
    public List<MouvementStock> listerMouvements(Long offreId, int limite, int offset) {
        int lim = Math.min(Math.max(1, limite), 50);
        String sql = "SELECT id, offre_id, type_mouvement, quantite, motif, date_mouvement " +
                     "FROM mouvement_stock WHERE offre_id = ? ORDER BY date_mouvement DESC, id DESC LIMIT ? OFFSET ?";
        List<MouvementStock> liste = new ArrayList<>();
        Connection conn = null;
        try {
            conn = pool.emprunter();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, offreId);
                ps.setInt(2, lim);
                ps.setInt(3, Math.max(0, offset));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        MouvementStock m = new MouvementStock();
                        m.setId(rs.getLong("id"));
                        m.setOffreId(rs.getLong("offre_id"));
                        m.setType(TypeMouvementStock.valueOf(rs.getString("type_mouvement")));
                        m.setQuantite(rs.getInt("quantite"));
                        m.setMotif(rs.getString("motif"));
                        m.setDateMouvement(rs.getTimestamp("date_mouvement").toLocalDateTime());
                        liste.add(m);
                    }
                }
            }
            return liste;
        } catch (SQLException e) {
            throw new IllegalStateException("Erreur SQL liste mouvements", e);
        } finally {
            pool.restituer(conn);
        }
    }

    private Offre mapper(ResultSet rs) throws SQLException {
        Offre o = new Offre();
        o.setId(rs.getLong("id"));
        o.setProduitId(rs.getLong("produit_id"));
        o.setBoutiqueId(rs.getLong("boutique_id"));
        o.setCategorieId(rs.getLong("categorie_id"));
        o.setCategorieNom(rs.getString("categorie_nom"));
        o.setNomProduit(rs.getString("produit_nom"));
        o.setMarqueProduit(rs.getString("produit_marque"));
        o.setNomBoutique(rs.getString("boutique_nom"));
        o.setNoteMoyenne(rs.getDouble("note_moyenne"));
        o.setPrix(rs.getBigDecimal("prix"));
        o.setEtat(EtatProduit.valueOf(rs.getString("etat")));
        o.setStockPhysique(rs.getInt("stock_physique"));
        o.setStockReserve(rs.getInt("stock_reserve"));
        o.setSeuilAlerte(rs.getInt("seuil_alerte"));
        o.setActive(rs.getBoolean("active"));
        o.setVersion(rs.getInt("version"));
        Timestamp ts = rs.getTimestamp("date_creation");
        if (ts != null) {
            o.setDateCreation(ts.toLocalDateTime());
        }
        return o;
    }
}
