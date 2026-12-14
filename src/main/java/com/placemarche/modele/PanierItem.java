package com.placemarche.modele;

import java.time.LocalDateTime;

/**
 * Ligne du panier client (EF-16).
 */
public class PanierItem {
    private Long id;
    private Long clientId;
    private Long offreId;
    private int quantite;
    private LocalDateTime dateAjout;

    public PanierItem() {
        this.dateAjout = LocalDateTime.now();
    }

    public PanierItem(Long clientId, Long offreId, int quantite) {
        this.clientId = clientId;
        this.offreId = offreId;
        this.quantite = quantite;
        this.dateAjout = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }

    public Long getOffreId() { return offreId; }
    public void setOffreId(Long offreId) { this.offreId = offreId; }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }

    public LocalDateTime getDateAjout() { return dateAjout; }
    public void setDateAjout(LocalDateTime dateAjout) { this.dateAjout = dateAjout; }
}
