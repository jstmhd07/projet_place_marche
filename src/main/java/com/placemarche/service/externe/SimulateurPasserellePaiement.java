package com.placemarche.service.externe;

import com.placemarche.modele.StatutPaiement;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulateur local de passerelle de paiement (mode test Stripe/PayDunya).
 */
public class SimulateurPasserellePaiement implements PasserellePaiement {
    private final Map<String, StatutPaiement> transactions = new ConcurrentHashMap<>();
    private boolean forcerEchec = false;

    public void setForcerEchec(boolean forcerEchec) {
        this.forcerEchec = forcerEchec;
    }

    @Override
    public ResultatTransaction initierPaiement(String referenceCommande, BigDecimal montant) {
        String refTx = "SIM-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        if (forcerEchec || montant == null || montant.compareTo(BigDecimal.ZERO) <= 0) {
            transactions.put(refTx, StatutPaiement.ECHEC);
            return new ResultatTransaction(refTx, StatutPaiement.ECHEC, "Paiement refusé en mode test.");
        }
        transactions.put(refTx, StatutPaiement.SUCCES);
        return new ResultatTransaction(refTx, StatutPaiement.SUCCES, "Paiement test approuvé pour " + referenceCommande);
    }

    @Override
    public ResultatTransaction verifierStatut(String referenceTransaction) {
        StatutPaiement statut = transactions.getOrDefault(referenceTransaction, StatutPaiement.ECHEC);
        return new ResultatTransaction(referenceTransaction, statut, "Statut vérifié : " + statut);
    }

    @Override
    public ResultatTransaction rembourser(String referenceTransaction, BigDecimal montant) {
        transactions.put(referenceTransaction, StatutPaiement.REMBOURSE);
        return new ResultatTransaction(referenceTransaction, StatutPaiement.REMBOURSE, "Remboursement test effectué");
    }
}
