package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Boutique vendeuse soumise à modération (EF-02, EF-03, RG-01).
 */
public class Boutique {
    private Long id;
    private Long vendeurId;
    private String nom;
    private String description;
    private String coordonneesReversement;
    private BigDecimal tauxCommission;
    private StatutBoutique statut;
    private LocalDateTime dateCreation;

    public Boutique() {
        this.statut = StatutBoutique.EN_ATTENTE;
        this.dateCreation = LocalDateTime.now();
    }

    public void valider() {
        this.statut = StatutBoutique.VALIDEE;
    }

    public void suspendre() {
        this.statut = StatutBoutique.SUSPENDUE;
    }

    public boolean estValidee() {
        return this.statut == StatutBoutique.VALIDEE;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getVendeurId() { return vendeurId; }
    public void setVendeurId(Long vendeurId) { this.vendeurId = vendeurId; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCoordonneesReversement() { return coordonneesReversement; }
    public void setCoordonneesReversement(String coordonneesReversement) { this.coordonneesReversement = coordonneesReversement; }

    public BigDecimal getTauxCommission() { return tauxCommission; }
    public void setTauxCommission(BigDecimal tauxCommission) { this.tauxCommission = tauxCommission; }

    public StatutBoutique getStatut() { return statut; }
    public void setStatut(StatutBoutique statut) { this.statut = statut; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}
