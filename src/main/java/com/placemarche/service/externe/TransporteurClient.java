package com.placemarche.service.externe;

import com.placemarche.modele.EvenementSuivi;

import java.util.List;

/**
 * Interface isolant le transporteur externe pour la génération d'événements de suivi (EF-25, EF-26).
 */
public interface TransporteurClient {
    String genererNumeroSuivi(String transporteur, Long sousCommandeId);

    List<EvenementSuivi> produireProgression(Long expeditionId, String transporteur);
}
