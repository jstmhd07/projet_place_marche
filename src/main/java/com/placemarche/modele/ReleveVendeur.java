package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Relevé financier vendeur sur une période (EF-23, EF-32).
 */
public class ReleveVendeur {
    private Long boutiqueId;
    private String nomBoutique;
    private LocalDateTime debut;
    private LocalDateTime fin;
    private int nombreSousCommandes;
    private BigDecimal chiffreAffairesBrut = BigDecimal.ZERO;
    private BigDecimal totalCommissions = BigDecimal.ZERO;
    private BigDecimal montantNetAReverser = BigDecimal.ZERO;

    public Long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(Long boutiqueId) { this.boutiqueId = boutiqueId; }

    public String getNomBoutique() { return nomBoutique; }
    public void setNomBoutique(String nomBoutique) { this.nomBoutique = nomBoutique; }

    public LocalDateTime getDebut() { return debut; }
    public void setDebut(LocalDateTime debut) { this.debut = debut; }

    public LocalDateTime getFin() { return fin; }
    public void setFin(LocalDateTime fin) { this.fin = fin; }

    public int getNombreSousCommandes() { return nombreSousCommandes; }
    public void setNombreSousCommandes(int nombreSousCommandes) { this.nombreSousCommandes = nombreSousCommandes; }

    public BigDecimal getChiffreAffairesBrut() { return chiffreAffairesBrut; }
    public void setChiffreAffairesBrut(BigDecimal chiffreAffairesBrut) { this.chiffreAffairesBrut = chiffreAffairesBrut; }

    public BigDecimal getTotalCommissions() { return totalCommissions; }
    public void setTotalCommissions(BigDecimal totalCommissions) { this.totalCommissions = totalCommissions; }

    public BigDecimal getMontantNetAReverser() { return montantNetAReverser; }
    public void setMontantNetAReverser(BigDecimal montantNetAReverser) { this.montantNetAReverser = montantNetAReverser; }
}
