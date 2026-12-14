package com.placemarche.service.exception;

/**
 * Exception de base pour les violations de règles de gestion.
 */
public class MetierException extends RuntimeException {
    public MetierException(String message) {
        super(message);
    }

    public MetierException(String message, Throwable cause) {
        super(message, cause);
    }
}
