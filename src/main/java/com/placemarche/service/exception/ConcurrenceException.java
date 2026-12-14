package com.placemarche.service.exception;

/**
 * Levée lors d'un conflit de verrouillage optimiste sur le stock (RG-07).
 */
public class ConcurrenceException extends MetierException {
    public ConcurrenceException(String message) {
        super(message);
    }
}
