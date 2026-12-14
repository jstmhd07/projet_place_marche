package com.placemarche.dao;

import com.placemarche.modele.PanierItem;

import java.sql.Connection;
import java.util.List;

/**
 * Persistance du panier client en base (EF-16).
 */
public interface PanierDao {
    List<PanierItem> listerParClient(Long clientId);
    void sauvegarderOuMettreAJour(Long clientId, Long offreId, int quantite);
    void supprimerLigne(Long clientId, Long offreId);
    void vider(Connection conn, Long clientId);
}
