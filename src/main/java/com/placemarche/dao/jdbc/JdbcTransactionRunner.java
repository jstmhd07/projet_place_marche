package com.placemarche.dao.jdbc;

import com.placemarche.dao.TransactionRunner;
import com.placemarche.service.exception.MetierException;
import com.placemarche.util.ConnectionPool;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Exécuteur de transactions JDBC explicites (setAutoCommit(false), commit, rollback).
 */
public class JdbcTransactionRunner implements TransactionRunner {
    private final ConnectionPool pool;

    public JdbcTransactionRunner(ConnectionPool pool) {
        this.pool = pool;
    }

    @Override
    public <T> T executer(TransactionCallback<T> action) {
        Connection conn = null;
        try {
            conn = pool.emprunter();
            conn.setAutoCommit(false);
            T resultat = action.executer(conn);
            conn.commit();
            return resultat;
        } catch (MetierException e) {
            rollbackSilencieux(conn);
            throw e;
        } catch (Exception e) {
            rollbackSilencieux(conn);
            throw new MetierException("Erreur lors de la transaction JDBC : " + e.getMessage(), e);
        } finally {
            pool.restituer(conn);
        }
    }

    private void rollbackSilencieux(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }
}
