package com.placemarche.service.exception;

/**
 * Levée lors d'une transition de statut interdite (RG-13).
 */
public class TransitionStatutInvalideException extends MetierException {
    public TransitionStatutInvalideException(String message) {
        super(message);
    }
}
