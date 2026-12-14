package com.placemarche.dao;

import com.placemarche.modele.Paiement;
import com.placemarche.modele.StatutPaiement;

import java.sql.Connection;
import java.util.Optional;

public interface PaiementDao {
    Paiement enregistrer(Connection conn, Paiement paiement);
    Optional<Paiement> trouverParReferenceTransaction(String referenceTransaction);
    Optional<Paiement> trouverParCommandeId(Long commandeId);
    void mettreAJourStatut(Connection conn, Long paiementId, StatutPaiement statut);
}
