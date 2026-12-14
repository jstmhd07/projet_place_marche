package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Transaction de paiement associée à une commande (EF-20, EF-21, EF-24, RG-10).
 */
public class Paiement {
    private Long id;
    private Long commandeId;
    private String referenceTransaction;
    private String fournisseur;
    private BigDecimal montant;
    private StatutPaiement statut;
    private LocalDateTime datePaiement;

    public Paiement() {
        this.datePaiement = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCommandeId() { return commandeId; }
    public void setCommandeId(Long commandeId) { this.commandeId = commandeId; }

    public String getReferenceTransaction() { return referenceTransaction; }
    public void setReferenceTransaction(String referenceTransaction) { this.referenceTransaction = referenceTransaction; }

    public String getFournisseur() { return fournisseur; }
    public void setFournisseur(String fournisseur) { this.fournisseur = fournisseur; }

    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal montant) { this.montant = montant; }

    public StatutPaiement getStatut() { return statut; }
    public void setStatut(StatutPaiement statut) { this.statut = statut; }

    public LocalDateTime getDatePaiement() { return datePaiement; }
    public void setDatePaiement(LocalDateTime datePaiement) { this.datePaiement = datePaiement; }
}
