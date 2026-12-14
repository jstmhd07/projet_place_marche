package com.placemarche.service.exception;

/**
 * Levée lors d'un échec d'authentification ou de création de compte (EF-01).
 */
public class AuthentificationException extends MetierException {
    public AuthentificationException(String message) {
        super(message);
    }
}
