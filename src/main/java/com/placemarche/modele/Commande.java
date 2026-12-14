package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Commande client découpée en sous-commandes par vendeur (EF-17, RG-06, RG-11, RG-12).
 */
public class Commande {
    private Long id;
    private Long clientId;
    private Long adresseLivraisonId;
    private String reference;
    private BigDecimal montantTotal = BigDecimal.ZERO;
    private StatutCommande statut = StatutCommande.EN_ATTENTE;
    private LocalDateTime dateCreation;
    private LocalDateTime dateExpiration;
    private List<SousCommande> sousCommandes = new ArrayList<>();

    public Commande() {
        this.dateCreation = LocalDateTime.now();
        this.dateExpiration = this.dateCreation.plusMinutes(15);
    }

    public BigDecimal calculerTotal() {
        this.montantTotal = sousCommandes.stream()
                .map(SousCommande::getSousTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return this.montantTotal;
    }

    public boolean estExpirable(LocalDateTime maintenant) {
        return this.statut == StatutCommande.EN_ATTENTE
                && this.dateExpiration != null
                && maintenant.isAfter(this.dateExpiration);
    }

    /**
     * RG-11 : annulable tant qu'aucune sous-commande n'est EXPEDIEE ou LIVREE.
     */
    public boolean peutEtreAnnulee() {
        if (statut == StatutCommande.ANNULEE || statut == StatutCommande.EXPIREE) {
            return false;
        }
        return sousCommandes.stream().noneMatch(sc ->
                sc.getStatut() == StatutSousCommande.EXPEDIEE || sc.getStatut() == StatutSousCommande.LIVREE);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }

    public Long getAdresseLivraisonId() { return adresseLivraisonId; }
    public void setAdresseLivraisonId(Long adresseLivraisonId) { this.adresseLivraisonId = adresseLivraisonId; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public BigDecimal getMontantTotal() { return montantTotal; }
    public void setMontantTotal(BigDecimal montantTotal) { this.montantTotal = montantTotal; }

    public StatutCommande getStatut() { return statut; }
    public void setStatut(StatutCommande statut) { this.statut = statut; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }

    public LocalDateTime getDateExpiration() { return dateExpiration; }
    public void setDateExpiration(LocalDateTime dateExpiration) { this.dateExpiration = dateExpiration; }

    public List<SousCommande> getSousCommandes() { return sousCommandes; }
    public void setSousCommandes(List<SousCommande> sousCommandes) { this.sousCommandes = sousCommandes; }
}
