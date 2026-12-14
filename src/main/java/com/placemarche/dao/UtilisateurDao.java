package com.placemarche.dao;

import com.placemarche.modele.Adresse;
import com.placemarche.modele.Utilisateur;

import java.util.List;
import java.util.Optional;

public interface UtilisateurDao {
    Utilisateur creer(Utilisateur utilisateur);
    Optional<Utilisateur> trouverParEmail(String email);
    Optional<Utilisateur> trouverParId(Long id);
    List<Adresse> listerAdresses(Long utilisateurId);
    Adresse creerAdresse(Adresse adresse);
}
