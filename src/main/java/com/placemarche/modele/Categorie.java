package com.placemarche.modele;

import java.math.BigDecimal;

/**
 * Catégorie hiérarchique du catalogue (EF-05, RG-08).
 */
public class Categorie {
    private Long id;
    private Long parentId;
    private String nom;
    private BigDecimal tauxCommission;

    public Categorie() {}

    public Categorie(Long id, Long parentId, String nom, BigDecimal tauxCommission) {
        this.id = id;
        this.parentId = parentId;
        this.nom = nom;
        this.tauxCommission = tauxCommission;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal tauxCommission) { this.tauxCommission = tauxCommission; }

    @Override
    public String toString() {
        return nom;
    }
}
