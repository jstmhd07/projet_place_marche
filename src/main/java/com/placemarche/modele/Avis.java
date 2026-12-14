package com.placemarche.modele;

import java.time.LocalDateTime;

/**
 * Avis client sur une offre reçue (EF-28, RG-14).
 */
public class Avis {
    private Long id;
    private Long clientId;
    private Long offreId;
    private Long ligneCommandeId;
    private int note;
    private String commentaire;
    private LocalDateTime dateAvis = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }

    public Long getOffreId() { return offreId; }
    public void setOffreId(Long offreId) { this.offreId = offreId; }

    public Long getLigneCommandeId() { return ligneCommandeId; }
    public void setLigneCommandeId(Long ligneCommandeId) { this.ligneCommandeId = ligneCommandeId; }

    public int getNote() { return note; }
    public void setNote(int note) { this.note = note; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }

    public LocalDateTime getDateAvis() { return dateAvis; }
    public void setDateAvis(LocalDateTime dateAvis) { this.dateAvis = dateAvis; }
}
