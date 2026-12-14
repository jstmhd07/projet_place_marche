package com.placemarche.dao;

import com.placemarche.modele.EtatProduit;
import com.placemarche.modele.MouvementStock;
import com.placemarche.modele.Offre;
import com.placemarche.modele.RechercheFacettes;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface OffreDao {
    Offre creer(Offre offre);
    Optional<Offre> trouverParId(Long id);
    Optional<Offre> trouverParBoutiqueProduitEtat(Long boutiqueId, Long produitId, EtatProduit etat);
    List<Offre> listerOffresActives(String recherche, Long categorieId, int limite, int offset);
    RechercheFacettes.Resultat rechercherAvecFacettes(RechercheFacettes.Critere critere);
    List<Offre> listerOffresParCurseur(Long dernierId, int limite);
    List<Offre> listerParBoutique(Long boutiqueId, int limite, int offset);
    void desactiverOffresBoutique(Connection conn, Long boutiqueId);
    void mettreAJourActive(Long offreId, boolean active);
    void ajusterStockPhysique(Connection conn, Long offreId, int deltaPhysique);
    boolean reserverStockOptimiste(Connection conn, Long offreId, int quantite, int versionAttendue);
    void decrementerStockDefinitif(Connection conn, Long offreId, int quantite);
    void libererStockReserve(Connection conn, Long offreId, int quantite);
    void enregistrerMouvement(Connection conn, MouvementStock mouvement);
    List<MouvementStock> listerMouvements(Long offreId, int limite, int offset);
}
