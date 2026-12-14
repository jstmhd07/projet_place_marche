package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Sous-commande propre à un vendeur (EF-17, RG-13).
 */
public class SousCommande {
    private Long id;
    private Long commandeId;
    private Long boutiqueId;
    private String numero;
    private BigDecimal sousTotal = BigDecimal.ZERO;
    private BigDecimal totalCommission = BigDecimal.ZERO;
    private BigDecimal netVendeur = BigDecimal.ZERO;
    private StatutSousCommande statut = StatutSousCommande.EN_ATTENTE;
    private LocalDateTime dateCreation;
    private List<LigneCommande> lignes = new ArrayList<>();

    public SousCommande() {
        this.dateCreation = LocalDateTime.now();
    }

    public void recalculerTotaux() {
        this.sousTotal = lignes.stream()
                .map(LigneCommande::getSousTotalLigne)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        this.totalCommission = lignes.stream()
                .map(LigneCommande::getMontantCommission)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        this.netVendeur = lignes.stream()
                .map(LigneCommande::getMontantNetVendeur)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void changerStatut(StatutSousCommande nouveauStatut) {
        if (!this.statut.peutTransitionnerVers(nouveauStatut)) {
            throw new IllegalStateException(
                    "Transition de statut interdite : " + this.statut + " -> " + nouveauStatut);
        }
        this.statut = nouveauStatut;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCommandeId() { return commandeId; }
    public void setCommandeId(Long commandeId) { this.commandeId = commandeId; }

    public Long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(Long boutiqueId) { this.boutiqueId = boutiqueId; }

    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }

    public BigDecimal getSousTotal() { return sousTotal; }
    public void setSousTotal(BigDecimal sousTotal) { this.sousTotal = sousTotal; }

    public BigDecimal getTotalCommission() { return totalCommission; }
    public void setTotalCommission(BigDecimal totalCommission) { this.totalCommission = totalCommission; }

    public BigDecimal getNetVendeur() { return netVendeur; }
    public void setNetVendeur(BigDecimal netVendeur) { this.netVendeur = netVendeur; }

    public StatutSousCommande getStatut() { return statut; }
    public void setStatut(StatutSousCommande statut) { this.statut = statut; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }

    public List<LigneCommande> getLignes() { return lignes; }
    public void setLignes(List<LigneCommande> lignes) { this.lignes = lignes; }
}
