package com.placemarche.service.externe;

import com.placemarche.modele.StatutPaiement;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

/**
 * Implémentation HTTP de la passerelle de paiement utilisant java.net.http.HttpClient (EF-20)
 * vers une API de test (ex. Stripe mode test / PayDunya sandbox) configurée par URL et clé.
 */
public class HttpPasserellePaiement implements PasserellePaiement {
    private final HttpClient httpClient;
    private final String endpointUrl;
    private final String apiKey;

    public HttpPasserellePaiement(String endpointUrl, String apiKey) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.endpointUrl = endpointUrl;
        this.apiKey = apiKey;
    }

    @Override
    public ResultatTransaction initierPaiement(String referenceCommande, BigDecimal montant) {
        try {
            String body = "reference=" + referenceCommande + "&montant=" + montant.toPlainString() + "&devise=XOF";
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpointUrl + "/transactions"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                String ref = "HTTP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                return new ResultatTransaction(ref, StatutPaiement.SUCCES, "Réponse HTTP " + response.statusCode());
            }
            return new ResultatTransaction("HTTP-ERR", StatutPaiement.ECHEC, "Code HTTP " + response.statusCode());
        } catch (Exception e) {
            return new ResultatTransaction("HTTP-ERR", StatutPaiement.ECHEC, "Erreur réseau passerelle : " + e.getMessage());
        }
    }

    @Override
    public ResultatTransaction verifierStatut(String referenceTransaction) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpointUrl + "/transactions/" + referenceTransaction))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + apiKey)
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            StatutPaiement statut = (response.statusCode() >= 200 && response.statusCode() < 300)
                    ? StatutPaiement.SUCCES
                    : StatutPaiement.ECHEC;
            return new ResultatTransaction(referenceTransaction, statut, "Vérifié via HttpClient");
        } catch (Exception e) {
            return new ResultatTransaction(referenceTransaction, StatutPaiement.ECHEC, e.getMessage());
        }
    }

    @Override
    public ResultatTransaction rembourser(String referenceTransaction, BigDecimal montant) {
        try {
            String body = "reference=" + referenceTransaction + "&montant=" + montant.toPlainString();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpointUrl + "/refunds"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            StatutPaiement statut = (response.statusCode() >= 200 && response.statusCode() < 300)
                    ? StatutPaiement.REMBOURSE
                    : StatutPaiement.ECHEC;
            return new ResultatTransaction(referenceTransaction, statut, "Remboursement HTTP " + response.statusCode());
        } catch (Exception e) {
            return new ResultatTransaction(referenceTransaction, StatutPaiement.ECHEC, e.getMessage());
        }
    }
}
