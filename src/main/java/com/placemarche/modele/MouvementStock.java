package com.placemarche.modele;

import java.time.LocalDateTime;

/**
 * Mouvement d'historique sur le stock d'une offre (EF-13).
 */
public class MouvementStock {
    private Long id;
    private Long offreId;
    private TypeMouvementStock type;
    private int quantite;
    private String motif;
    private LocalDateTime dateMouvement;

    public MouvementStock() {
        this.dateMouvement = LocalDateTime.now();
    }

    public MouvementStock(Long offreId, TypeMouvementStock type, int quantite, String motif) {
        this.offreId = offreId;
        this.type = type;
        this.quantite = quantite;
        this.motif = motif;
        this.dateMouvement = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getOffreId() { return offreId; }
    public void setOffreId(Long offreId) { this.offreId = offreId; }

    public TypeMouvementStock getType() { return type; }
    public void setType(TypeMouvementStock type) { this.type = type; }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }

    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }

    public LocalDateTime getDateMouvement() { return dateMouvement; }
    public void setDateMouvement(LocalDateTime dateMouvement) { this.dateMouvement = dateMouvement; }
}
