package com.placemarche.modele;

import java.time.LocalDateTime;

/**
 * Compte utilisateur (Client, Vendeur ou Administrateur).
 */
public class Utilisateur {
    private Long id;
    private String nom;
    private String email;
    private String motDePasseHash;
    private String telephone;
    private Role role;
    private LocalDateTime dateCreation;

    public Utilisateur() {
        this.dateCreation = LocalDateTime.now();
    }

    public Utilisateur(Long id, String nom, String email, String motDePasseHash, String telephone, Role role) {
        this.id = id;
        this.nom = nom;
        this.email = email;
        this.motDePasseHash = motDePasseHash;
        this.telephone = telephone;
        this.role = role;
        this.dateCreation = LocalDateTime.now();
    }

    public boolean verifierRole(Role attendu) {
        return this.role != null && this.role == attendu;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getMotDePasseHash() { return motDePasseHash; }
    public void setMotDePasseHash(String motDePasseHash) { this.motDePasseHash = motDePasseHash; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}
