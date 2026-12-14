package com.placemarche.dao;

import java.sql.Connection;

/**
 * Abstraction permettant à la couche service d'exécuter des transactions JDBC explicites.
 */
public interface TransactionRunner {
    @FunctionalInterface
    interface TransactionCallback<T> {
        T executer(Connection conn) throws Exception;
    }

    <T> T executer(TransactionCallback<T> action);
}
