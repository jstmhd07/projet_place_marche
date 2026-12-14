package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.TransactionRunner;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.Role;
import com.placemarche.modele.StatutBoutique;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.exception.MetierException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Gestion et modération des boutiques vendeurs (EF-02, EF-03, RG-01).
 */
public class BoutiqueService {
    private final BoutiqueDao boutiqueDao;
    private final OffreDao offreDao;
    private final TransactionRunner txRunner;
    private final AuthService authService;

    public BoutiqueService(BoutiqueDao boutiqueDao, OffreDao offreDao, TransactionRunner txRunner, AuthService authService) {
        this.boutiqueDao = boutiqueDao;
        this.offreDao = offreDao;
        this.txRunner = txRunner;
        this.authService = authService;
    }

    public Boutique demanderOuverture(String nom, String description, String coordonneesReversement) {
        Utilisateur vendeur = authService.exigerRole(Role.VENDEUR);
        if (nom == null || nom.isBlank() || coordonneesReversement == null || coordonneesReversement.isBlank()) {
            throw new MetierException("Le nom de boutique et les coordonnées de reversement sont obligatoires.");
        }
        if (boutiqueDao.trouverParVendeurId(vendeur.getId()).isPresent()) {
            throw new MetierException("Ce vendeur possède déjà une boutique.");
        }
        Boutique b = new Boutique();
        b.setVendeurId(vendeur.getId());
        b.setNom(nom.trim());
        b.setDescription(description != null ? description.trim() : "");
        b.setCoordonneesReversement(coordonneesReversement.trim());
        b.setStatut(StatutBoutique.EN_ATTENTE);
        return boutiqueDao.creer(b);
    }

    public void validerBoutique(Long boutiqueId) {
        authService.exigerRole(Role.ADMIN);
        boutiqueDao.trouverParId(boutiqueId)
                .orElseThrow(() -> new MetierException("Boutique introuvable."));
        txRunner.executer(conn -> {
            boutiqueDao.mettreAJourStatut(conn, boutiqueId, StatutBoutique.VALIDEE);
            return null;
        });
    }

    /**
     * RG-01 : la suspension d'une boutique désactive toutes ses offres dans la même transaction.
     */
    public void suspendreBoutique(Long boutiqueId) {
        authService.exigerRole(Role.ADMIN);
        boutiqueDao.trouverParId(boutiqueId)
                .orElseThrow(() -> new MetierException("Boutique introuvable."));
        txRunner.executer(conn -> {
            boutiqueDao.mettreAJourStatut(conn, boutiqueId, StatutBoutique.SUSPENDUE);
            offreDao.desactiverOffresBoutique(conn, boutiqueId);
            return null;
        });
    }

    public Optional<Boutique> trouverMaBoutique() {
        Utilisateur vendeur = authService.exigerRole(Role.VENDEUR);
        return boutiqueDao.trouverParVendeurId(vendeur.getId());
    }

    public List<Boutique> listerBoutiques(int limite, int offset) {
        authService.exigerRole(Role.ADMIN);
        return boutiqueDao.listerToutes(limite, offset);
    }

    public Boutique exigerBoutiqueValideePourVendeur(Long vendeurId) {
        Boutique b = boutiqueDao.trouverParVendeurId(vendeurId)
                .orElseThrow(() -> new MetierException("Aucune boutique associée à ce vendeur."));
        if (!b.estValidee()) {
            throw new MetierException("Seule une boutique VALIDEE peut publier des offres (RG-01).");
        }
        return b;
    }
}
