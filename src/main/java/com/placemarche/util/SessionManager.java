package com.placemarche.util;

import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;

/**
 * Session de l'utilisateur connecté dans l'application desktop.
 */
public class SessionManager {
    private Utilisateur utilisateurConnecte;

    public void connecter(Utilisateur utilisateur) {
        this.utilisateurConnecte = utilisateur;
    }

    public void deconnecter() {
        this.utilisateurConnecte = null;
    }

    public Utilisateur getUtilisateurConnecte() {
        return utilisateurConnecte;
    }

    public boolean estConnecte() {
        return utilisateurConnecte != null;
    }

    public boolean aLeRole(Role role) {
        return utilisateurConnecte != null && utilisateurConnecte.verifierRole(role);
    }
}
