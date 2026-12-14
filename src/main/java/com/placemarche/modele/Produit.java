package com.placemarche.modele;

import java.time.LocalDateTime;

/**
 * Fiche produit générique pouvant être vendue par plusieurs vendeurs (EF-06, EF-07).
 */
public class Produit {
    private Long id;
    private Long categorieId;
    private String categorieNom;
    private String nom;
    private String description;
    private String marque;
    private String attributsJson;
    private LocalDateTime dateCreation;

    public Produit() {
        this.dateCreation = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCategorieId() { return categorieId; }
    public void setCategorieId(Long categorieId) { this.categorieId = categorieId; }

    public String getCategorieNom() { return categorieNom; }
    public void setCategorieNom(String categorieNom) { this.categorieNom = categorieNom; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getMarque() { return marque; }
    public void setMarque(String marque) { this.marque = marque; }

    public String getAttributsJson() { return attributsJson; }
    public void setAttributsJson(String attributsJson) { this.attributsJson = attributsJson; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }

    @Override
    public String toString() {
        return marque != null && !marque.isBlank() ? nom + " (" + marque + ")" : nom;
    }
}
