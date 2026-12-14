package com.placemarche.service;

import com.placemarche.dao.UtilisateurDao;
import com.placemarche.modele.Adresse;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.exception.AccesRefuseException;
import com.placemarche.service.exception.AuthentificationException;
import com.placemarche.util.PasswordHasher;
import com.placemarche.util.SessionManager;

import java.util.List;

/**
 * Gestion des comptes, authentification PBKDF2 et adresses (EF-01, EF-04, RG-15).
 */
public class AuthService {
    private final UtilisateurDao utilisateurDao;
    private final SessionManager session;

    public AuthService(UtilisateurDao utilisateurDao, SessionManager session) {
        this.utilisateurDao = utilisateurDao;
        this.session = session;
    }

    public Utilisateur inscrire(String nom, String email, String motDePasse, String telephone, Role role) {
        if (nom == null || nom.isBlank() || email == null || email.isBlank()) {
            throw new AuthentificationException("Le nom et l'e-mail sont obligatoires.");
        }
        if (motDePasse == null || motDePasse.length() < 6) {
            throw new AuthentificationException("Le mot de passe doit contenir au moins 6 caractères.");
        }
        String emailNormalise = email.trim().toLowerCase();
        if (utilisateurDao.trouverParEmail(emailNormalise).isPresent()) {
            throw new AuthentificationException("Cet e-mail est déjà utilisé.");
        }
        Role roleCible = role == null ? Role.CLIENT : role;
        if (roleCible == Role.ADMIN) {
            throw new AccesRefuseException("L'inscription directe en administrateur est interdite.");
        }

        Utilisateur u = new Utilisateur();
        u.setNom(nom.trim());
        u.setEmail(emailNormalise);
        u.setMotDePasseHash(PasswordHasher.hash(motDePasse));
        u.setTelephone(telephone != null ? telephone.trim() : "");
        u.setRole(roleCible);
        return utilisateurDao.creer(u);
    }

    public Utilisateur connecter(String email, String motDePasse) {
        if (email == null || email.isBlank() || motDePasse == null) {
            throw new AuthentificationException("Identifiants incomplets.");
        }
        Utilisateur u = utilisateurDao.trouverParEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new AuthentificationException("E-mail ou mot de passe incorrect."));
        if (!PasswordHasher.verifier(motDePasse, u.getMotDePasseHash())) {
            throw new AuthentificationException("E-mail ou mot de passe incorrect.");
        }
        session.connecter(u);
        return u;
    }

    public void deconnecter() {
        session.deconnecter();
    }

    public Adresse ajouterAdresse(String libelle, String rue, String ville, String pays, boolean parDefaut) {
        Utilisateur courant = exigerConnecte();
        if (libelle == null || libelle.isBlank() || rue == null || rue.isBlank() || ville == null || ville.isBlank()) {
            throw new IllegalArgumentException("Libellé, rue et ville sont obligatoires.");
        }
        Adresse a = new Adresse(null, courant.getId(), libelle.trim(), rue.trim(), ville.trim(),
                pays == null || pays.isBlank() ? "Sénégal" : pays.trim(), parDefaut);
        return utilisateurDao.creerAdresse(a);
    }

    public List<Adresse> listerMesAdresses() {
        Utilisateur courant = exigerConnecte();
        return utilisateurDao.listerAdresses(courant.getId());
    }

    public Utilisateur exigerConnecte() {
        Utilisateur u = session.getUtilisateurConnecte();
        if (u == null) {
            throw new AccesRefuseException("Vous devez être connecté pour effectuer cette action.");
        }
        return u;
    }

    public Utilisateur exigerRole(Role role) {
        Utilisateur u = exigerConnecte();
        if (!u.verifierRole(role)) {
            throw new AccesRefuseException("Action réservée au rôle " + role + ".");
        }
        return u;
    }
}
