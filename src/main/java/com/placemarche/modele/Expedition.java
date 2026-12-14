package com.placemarche.modele;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Expédition d'une sous-commande vendeur (EF-25, EF-26, EF-27).
 */
public class Expedition {
    private Long id;
    private Long sousCommandeId;
    private String transporteur;
    private String numeroSuivi;
    private StatutExpedition statutActuel = StatutExpedition.PREPAREE;
    private LocalDateTime dateCreation = LocalDateTime.now();
    private List<EvenementSuivi> evenements = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSousCommandeId() { return sousCommandeId; }
    public void setSousCommandeId(Long sousCommandeId) { this.sousCommandeId = sousCommandeId; }

    public String getTransporteur() { return transporteur; }
    public void setTransporteur(String transporteur) { this.transporteur = transporteur; }

    public String getNumeroSuivi() { return numeroSuivi; }
    public void setNumeroSuivi(String numeroSuivi) { this.numeroSuivi = numeroSuivi; }

    public StatutExpedition getStatutActuel() { return statutActuel; }
    public void setStatutActuel(StatutExpedition statutActuel) { this.statutActuel = statutActuel; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }

    public List<EvenementSuivi> getEvenements() { return evenements; }
    public void setEvenements(List<EvenementSuivi> evenements) { this.evenements = evenements; }
}
