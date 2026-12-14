package com.placemarche.modele;

/**
 * Adresse de livraison d'un client (EF-04).
 */
public class Adresse {
    private Long id;
    private Long utilisateurId;
    private String libelle;
    private String rue;
    private String ville;
    private String pays;
    private boolean estParDefaut;

    public Adresse() {}

    public Adresse(Long id, Long utilisateurId, String libelle, String rue, String ville, String pays, boolean estParDefaut) {
        this.id = id;
        this.utilisateurId = utilisateurId;
        this.libelle = libelle;
        this.rue = rue;
        this.ville = ville;
        this.pays = pays;
        this.estParDefaut = estParDefaut;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUtilisateurId() { return utilisateurId; }
    public void setUtilisateurId(Long utilisateurId) { this.utilisateurId = utilisateurId; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getRue() { return rue; }
    public void setRue(String rue) { this.rue = rue; }

    public String getVille() { return ville; }
    public void setVille(String ville) { this.ville = ville; }

    public String getPays() { return pays; }
    public void setPays(String pays) { this.pays = pays; }

    public boolean isEstParDefaut() { return estParDefaut; }
    public void setEstParDefaut(boolean estParDefaut) { this.estParDefaut = estParDefaut; }

    @Override
    public String toString() {
        return libelle + " — " + rue + ", " + ville + " (" + pays + ")";
    }
}
