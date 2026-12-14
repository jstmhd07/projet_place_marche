package com.placemarche.modele;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Offre commerciale d'un vendeur sur un produit donné (EF-07, RG-02, RG-03, RG-07).
 */
public class Offre {
    private Long id;
    private Long produitId;
    private Long boutiqueId;
    private Long categorieId;
    private String categorieNom;
    private String nomProduit;
    private String marqueProduit;
    private String nomBoutique;
    private double noteMoyenne;
    private BigDecimal prix;
    private EtatProduit etat;
    private int stockPhysique;
    private int stockReserve;
    private int seuilAlerte;
    private boolean active;
    private int version;
    private LocalDateTime dateCreation;

    public Offre() {
        this.etat = EtatProduit.NEUF;
        this.active = true;
        this.seuilAlerte = 5;
        this.dateCreation = LocalDateTime.now();
    }

    /**
     * RG-03 : stock disponible = stock physique - stock réservé.
     */
    public int getStockDisponible() {
        return stockPhysique - stockReserve;
    }

    public boolean estSousSeuilAlerte() {
        return stockPhysique <= seuilAlerte;
    }

    public void reserverStock(int quantite) {
        if (quantite <= 0 || quantite > getStockDisponible()) {
            throw new IllegalArgumentException("Quantité invalide ou stock disponible insuffisant.");
        }
        this.stockReserve += quantite;
    }

    public void libererStock(int quantite) {
        if (quantite <= 0 || quantite > this.stockReserve) {
            throw new IllegalArgumentException("Quantité à libérer supérieure au stock réservé.");
        }
        this.stockReserve -= quantite;
    }

    public void decrementerStockDefinitif(int quantite) {
        if (quantite <= 0 || quantite > this.stockReserve || quantite > this.stockPhysique) {
            throw new IllegalArgumentException("Impossible de décrémenter définitivement le stock.");
        }
        this.stockReserve -= quantite;
        this.stockPhysique -= quantite;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProduitId() { return produitId; }
    public void setProduitId(Long produitId) { this.produitId = produitId; }

    public Long getBoutiqueId() { return boutiqueId; }
    public void setBoutiqueId(Long boutiqueId) { this.boutiqueId = boutiqueId; }

    public Long getCategorieId() { return categorieId; }
    public void setCategorieId(Long categorieId) { this.categorieId = categorieId; }

    public String getCategorieNom() { return categorieNom; }
    public void setCategorieNom(String categorieNom) { this.categorieNom = categorieNom; }

    public double getNoteMoyenne() { return noteMoyenne; }
    public void setNoteMoyenne(double noteMoyenne) { this.noteMoyenne = noteMoyenne; }

    public String getNomProduit() { return nomProduit; }
    public void setNomProduit(String nomProduit) { this.nomProduit = nomProduit; }

    public String getMarqueProduit() { return marqueProduit; }
    public void setMarqueProduit(String marqueProduit) { this.marqueProduit = marqueProduit; }

    public String getNomBoutique() { return nomBoutique; }
    public void setNomBoutique(String nomBoutique) { this.nomBoutique = nomBoutique; }

    public BigDecimal getPrix() { return prix; }
    public void setPrix(BigDecimal prix) { this.prix = prix; }

    public EtatProduit getEtat() { return etat; }
    public void setEtat(EtatProduit etat) { this.etat = etat; }

    public int getStockPhysique() { return stockPhysique; }
    public void setStockPhysique(int stockPhysique) { this.stockPhysique = stockPhysique; }

    public int getStockReserve() { return stockReserve; }
    public void setStockReserve(int stockReserve) { this.stockReserve = stockReserve; }

    public int getSeuilAlerte() { return seuilAlerte; }
    public void setSeuilAlerte(int seuilAlerte) { this.seuilAlerte = seuilAlerte; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}
