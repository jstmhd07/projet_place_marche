package com.placemarche.service.exception;

/**
 * Levée lorsqu'une quantité demandée dépasse le stock disponible (RG-03, RG-04).
 */
public class StockInsuffisantException extends MetierException {
    public StockInsuffisantException(String message) {
        super(message);
    }
}
