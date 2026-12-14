package com.placemarche.service;

import com.placemarche.dao.OffreDao;
import com.placemarche.dao.PanierDao;
import com.placemarche.modele.Offre;
import com.placemarche.modele.PanierItem;
import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.exception.MetierException;
import com.placemarche.service.exception.StockInsuffisantException;

import java.util.List;

/**
 * Gestion persistée du panier client (EF-16, RG-04).
 */
public class PanierService {
    private final PanierDao panierDao;
    private final OffreDao offreDao;
    private final AuthService authService;

    public PanierService(PanierDao panierDao, OffreDao offreDao, AuthService authService) {
        this.panierDao = panierDao;
        this.offreDao = offreDao;
        this.authService = authService;
    }

    public List<PanierItem> listerMonPanier() {
        Utilisateur client = authService.exigerRole(Role.CLIENT);
        return panierDao.listerParClient(client.getId());
    }

    public void ajouterOuMettreAJour(Long offreId, int quantite) {
        Utilisateur client = authService.exigerRole(Role.CLIENT);
        if (quantite <= 0) {
            throw new MetierException("La quantité doit être supérieure à zéro.");
        }
        Offre offre = offreDao.trouverParId(offreId)
                .orElseThrow(() -> new MetierException("Offre introuvable."));
        if (!offre.isActive()) {
            throw new MetierException("Cette offre n'est plus active.");
        }
        if (quantite > offre.getStockDisponible()) {
            throw new StockInsuffisantException(
                    "Stock disponible insuffisant (" + offre.getStockDisponible() + ") (RG-04).");
        }
        panierDao.sauvegarderOuMettreAJour(client.getId(), offreId, quantite);
    }

    public void retirerLigne(Long offreId) {
        Utilisateur client = authService.exigerRole(Role.CLIENT);
        panierDao.supprimerLigne(client.getId(), offreId);
    }
}
