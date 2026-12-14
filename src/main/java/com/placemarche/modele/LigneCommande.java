package com.placemarche.modele;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Ligne de commande avec prix figé et calcul de commission en BigDecimal (RG-05, RG-09).
 */
public class LigneCommande {
    private Long id;
    private Long sousCommandeId;
    private Long offreId;
    private int quantite;
    private BigDecimal prixUnitaireFige;
    private BigDecimal tauxCommissionApplique;
    private BigDecimal montantCommission;
    private BigDecimal montantNetVendeur;

    public LigneCommande() {}

    public LigneCommande(Long offreId, int quantite, BigDecimal prixUnitaireFige, BigDecimal tauxCommissionApplique) {
        this.offreId = offreId;
        this.quantite = quantite;
        this.prixUnitaireFige = prixUnitaireFige.setScale(2, RoundingMode.HALF_UP);
        this.tauxCommissionApplique = tauxCommissionApplique;
        calculerMontants();
    }

    public BigDecimal getSousTotalLigne() {
        return prixUnitaireFige.multiply(BigDecimal.valueOf(quantite)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * RG-09 : commission = prix * qte * taux ; net vendeur = sous-total - commission.
     */
    public void calculerMontants() {
        BigDecimal sousTotal = getSousTotalLigne();
        this.montantCommission = sousTotal.multiply(tauxCommissionApplique).setScale(2, RoundingMode.HALF_UP);
        this.montantNetVendeur = sousTotal.subtract(this.montantCommission).setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSousCommandeId() { return sousCommandeId; }
    public void setSousCommandeId(Long sousCommandeId) { this.sousCommandeId = sousCommandeId; }

    public Long getOffreId() { return offreId; }
    public void setOffreId(Long offreId) { this.offreId = offreId; }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }

    public BigDecimal getPrixUnitaireFige() { return prixUnitaireFige; }
    public void setPrixUnitaireFige(BigDecimal prixUnitaireFige) { this.prixUnitaireFige = prixUnitaireFige; }

    public BigDecimal getTauxCommissionApplique() { return tauxCommissionApplique; }
    public void setTauxCommissionApplique(BigDecimal tauxCommissionApplique) { this.tauxCommissionApplique = tauxCommissionApplique; }

    public BigDecimal getMontantCommission() { return montantCommission; }
    public void setMontantCommission(BigDecimal montantCommission) { this.montantCommission = montantCommission; }

    public BigDecimal getMontantNetVendeur() { return montantNetVendeur; }
    public void setMontantNetVendeur(BigDecimal montantNetVendeur) { this.montantNetVendeur = montantNetVendeur; }
}
