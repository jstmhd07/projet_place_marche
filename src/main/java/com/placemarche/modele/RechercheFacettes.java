package com.placemarche.modele;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Critères et résultats de la recherche à facettes (Module C : EF-09 à EF-12).
 */
public class RechercheFacettes {

    public enum Tri {
        PERTINENCE,
        PRIX_CROISSANT,
        PRIX_DECROISSANT,
        NOUVEAUTE
    }

    public static class Critere {
        private String motCle;
        private Long categorieId;
        private BigDecimal prixMin;
        private BigDecimal prixMax;
        private Long boutiqueId;
        private String marque;
        private EtatProduit etat;
        private String attributFiltre;
        private boolean uniquementDisponibles;
        private Double noteMinimale;
        private Tri tri = Tri.PERTINENCE;
        private int page = 0;
        private int taillePage = 20;

        public String getMotCle() { return motCle; }
        public void setMotCle(String motCle) { this.motCle = motCle; }

        public Long getCategorieId() { return categorieId; }
        public void setCategorieId(Long categorieId) { this.categorieId = categorieId; }

        public BigDecimal getPrixMin() { return prixMin; }
        public void setPrixMin(BigDecimal prixMin) { this.prixMin = prixMin; }

        public BigDecimal getPrixMax() { return prixMax; }
        public void setPrixMax(BigDecimal prixMax) { this.prixMax = prixMax; }

        public Long getBoutiqueId() { return boutiqueId; }
        public void setBoutiqueId(Long boutiqueId) { this.boutiqueId = boutiqueId; }

        public String getMarque() { return marque; }
        public void setMarque(String marque) { this.marque = marque; }

        public EtatProduit getEtat() { return etat; }
        public void setEtat(EtatProduit etat) { this.etat = etat; }

        public String getAttributFiltre() { return attributFiltre; }
        public void setAttributFiltre(String attributFiltre) { this.attributFiltre = attributFiltre; }

        public boolean isUniquementDisponibles() { return uniquementDisponibles; }
        public void setUniquementDisponibles(boolean uniquementDisponibles) { this.uniquementDisponibles = uniquementDisponibles; }

        public Double getNoteMinimale() { return noteMinimale; }
        public void setNoteMinimale(Double noteMinimale) { this.noteMinimale = noteMinimale; }

        public Tri getTri() { return tri; }
        public void setTri(Tri tri) { this.tri = tri; }

        public int getPage() { return Math.max(0, page); }
        public void setPage(int page) { this.page = page; }

        public int getTaillePage() { return Math.min(50, Math.max(1, taillePage)); }
        public void setTaillePage(int taillePage) { this.taillePage = taillePage; }
    }

    public static class Resultat {
        private List<Offre> offres;
        private long totalResultats;
        private Map<String, Long> facetteCategories = new LinkedHashMap<>();
        private Map<String, Long> facetteMarques = new LinkedHashMap<>();
        private Map<String, Long> facetteBoutiques = new LinkedHashMap<>();
        private Map<String, Long> facetteEtats = new LinkedHashMap<>();

        public List<Offre> getOffres() { return offres; }
        public void setOffres(List<Offre> offres) { this.offres = offres; }

        public long getTotalResultats() { return totalResultats; }
        public void setTotalResultats(long totalResultats) { this.totalResultats = totalResultats; }

        public Map<String, Long> getFacetteCategories() { return facetteCategories; }
        public void setFacetteCategories(Map<String, Long> facetteCategories) { this.facetteCategories = facetteCategories; }

        public Map<String, Long> getFacetteMarques() { return facetteMarques; }
        public void setFacetteMarques(Map<String, Long> facetteMarques) { this.facetteMarques = facetteMarques; }

        public Map<String, Long> getFacetteBoutiques() { return facetteBoutiques; }
        public void setFacetteBoutiques(Map<String, Long> facetteBoutiques) { this.facetteBoutiques = facetteBoutiques; }

        public Map<String, Long> getFacetteEtats() { return facetteEtats; }
        public void setFacetteEtats(Map<String, Long> facetteEtats) { this.facetteEtats = facetteEtats; }
    }
}
