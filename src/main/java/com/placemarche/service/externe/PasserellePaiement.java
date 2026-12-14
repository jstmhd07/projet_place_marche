package com.placemarche.service.externe;

import com.placemarche.modele.StatutPaiement;

import java.math.BigDecimal;

/**
 * Interface isolant la passerelle de paiement en mode test (EF-20, EF-21, EF-24).
 */
public interface PasserellePaiement {
    record ResultatTransaction(String referenceTransaction, StatutPaiement statut, String message) {}

    ResultatTransaction initierPaiement(String referenceCommande, BigDecimal montant);

    ResultatTransaction verifierStatut(String referenceTransaction);

    ResultatTransaction rembourser(String referenceTransaction, BigDecimal montant);
}
