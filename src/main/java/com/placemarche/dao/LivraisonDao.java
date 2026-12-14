package com.placemarche.dao;

import com.placemarche.modele.Avis;
import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.Expedition;
import com.placemarche.modele.StatutExpedition;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface LivraisonDao {
    Expedition creerExpedition(Connection conn, Expedition expedition);
    void ajouterEvenement(Connection conn, EvenementSuivi evenement);
    void mettreAJourStatutExpedition(Connection conn, Long expeditionId, StatutExpedition statut);
    Optional<Expedition> trouverExpeditionParSousCommande(Long sousCommandeId);
    Avis creerAvis(Avis avis);
    boolean existeAvisPourLigne(Long ligneCommandeId);
    List<Avis> listerAvisOffre(Long offreId, int limite, int offset);
}
