package com.placemarche.modele;

/**
 * Statut d'une sous-commande par vendeur avec validation des transitions (RG-13).
 */
public enum StatutSousCommande {
    EN_ATTENTE,
    PAYEE,
    EN_PREPARATION,
    EXPEDIEE,
    LIVREE,
    ANNULEE;

    /**
     * Vérifie si la transition vers {@code cible} respecte RG-13 :
     * EN_ATTENTE -> PAYEE -> EN_PREPARATION -> EXPEDIEE -> LIVREE
     * (et annulation autorisée avant EXPEDIEE selon RG-11).
     */
    public boolean peutTransitionnerVers(StatutSousCommande cible) {
        if (cible == null) {
            return false;
        }
        return switch (this) {
            case EN_ATTENTE -> cible == PAYEE || cible == ANNULEE;
            case PAYEE -> cible == EN_PREPARATION || cible == ANNULEE;
            case EN_PREPARATION -> cible == EXPEDIEE || cible == ANNULEE;
            case EXPEDIEE -> cible == LIVREE;
            case LIVREE, ANNULEE -> false;
        };
    }
}
