package com.placemarche.modele;

/**
 * Statut global d'une commande client (RG-06, RG-11, RG-12).
 */
public enum StatutCommande {
    EN_ATTENTE,
    PAYEE,
    EXPIREE,
    ANNULEE,
    EN_PREPARATION,
    EXPEDIEE,
    LIVREE
}
