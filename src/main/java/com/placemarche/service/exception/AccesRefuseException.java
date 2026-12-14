package com.placemarche.service.exception;

/**
 * Levée lorsque l'utilisateur n'a pas le rôle ou la propriété requise (RG-15).
 */
public class AccesRefuseException extends MetierException {
    public AccesRefuseException(String message) {
        super(message);
    }
}
