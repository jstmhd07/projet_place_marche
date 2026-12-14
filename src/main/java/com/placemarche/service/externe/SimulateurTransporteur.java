package com.placemarche.service.externe;

import com.placemarche.modele.EvenementSuivi;
import com.placemarche.modele.StatutExpedition;

import java.util.List;
import java.util.UUID;

/**
 * Simulateur de transporteur produisant les événements horodatés de suivi (EF-26).
 */
public class SimulateurTransporteur implements TransporteurClient {
    @Override
    public String genererNumeroSuivi(String transporteur, Long sousCommandeId) {
        String prefix = (transporteur != null && transporteur.length() >= 3)
                ? transporteur.substring(0, 3).toUpperCase()
                : "TRK";
        return prefix + "-" + sousCommandeId + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @Override
    public List<EvenementSuivi> produireProgression(Long expeditionId, String transporteur) {
        return List.of(
                new EvenementSuivi(expeditionId, StatutExpedition.PREPAREE, "Entrepôt vendeur", "Colis préparé et étiqueté"),
                new EvenementSuivi(expeditionId, StatutExpedition.EXPEDIEE, "Hub " + transporteur, "Pris en charge par " + transporteur),
                new EvenementSuivi(expeditionId, StatutExpedition.EN_TRANSIT, "Plateforme Dakar", "En cours d'acheminement"),
                new EvenementSuivi(expeditionId, StatutExpedition.LIVREE, "Adresse client", "Colis remis au destinataire")
        );
    }
}
