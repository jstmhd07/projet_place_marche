package com.placemarche.dao;

import com.placemarche.modele.Commande;
import com.placemarche.modele.SousCommande;
import com.placemarche.modele.StatutCommande;
import com.placemarche.modele.StatutSousCommande;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CommandeDao {
    Commande sauvegarderCommande(Connection conn, Commande commande);
    Optional<Commande> trouverCommandeParId(Long id);
    Optional<SousCommande> trouverSousCommandeParId(Long id);
    void mettreAJourStatutCommande(Connection conn, Long commandeId, StatutCommande statut);
    void mettreAJourStatutSousCommande(Connection conn, Long sousCommandeId, StatutSousCommande statut);
    List<Commande> listerCommandesExpirables(LocalDateTime maintenant);
    List<Commande> listerParClient(Long clientId, int limite, int offset);
    List<SousCommande> listerSousCommandesParBoutique(Long boutiqueId, int limite, int offset);
    List<SousCommande> listerSousCommandesPayeesParBoutique(Long boutiqueId, LocalDateTime debut, LocalDateTime fin);
    List<SousCommande> listerToutesSousCommandes(int limite, int offset);
}
