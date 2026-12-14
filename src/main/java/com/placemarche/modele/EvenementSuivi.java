package com.placemarche.modele;

import java.time.LocalDateTime;

/**
 * Événement horodaté de suivi d'un colis (EF-26, EF-27).
 */
public class EvenementSuivi {
    private Long id;
    private Long expeditionId;
    private StatutExpedition statut;
    private String lieu;
    private String commentaire;
    private LocalDateTime dateEvenement;

    public EvenementSuivi() {
        this.dateEvenement = LocalDateTime.now();
    }

    public EvenementSuivi(Long expeditionId, StatutExpedition statut, String lieu, String commentaire) {
        this.expeditionId = expeditionId;
        this.statut = statut;
        this.lieu = lieu;
        this.commentaire = commentaire;
        this.dateEvenement = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getExpeditionId() { return expeditionId; }
    public void setExpeditionId(Long expeditionId) { this.expeditionId = expeditionId; }

    public StatutExpedition getStatut() { return statut; }
    public void setStatut(StatutExpedition statut) { this.statut = statut; }

    public String getLieu() { return lieu; }
    public void setLieu(String lieu) { this.lieu = lieu; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }

    public LocalDateTime getDateEvenement() { return dateEvenement; }
    public void setDateEvenement(LocalDateTime dateEvenement) { this.dateEvenement = dateEvenement; }
}
