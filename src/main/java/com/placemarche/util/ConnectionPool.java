package com.placemarche.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Pool de connexions JDBC écrit à la main autour de BlockingQueue<Connection>.
 */
public class ConnectionPool {
    private final BlockingQueue<Connection> pool;
    private final String url;
    private final String user;
    private final String password;

    public ConnectionPool() {
        this(
            ConfigLoader.get("db.url", "jdbc:mysql://localhost:3306/place_marche?useSSL=false&serverTimezone=UTC"),
            ConfigLoader.get("db.user", "root"),
            ConfigLoader.get("db.password", ""),
            ConfigLoader.getInt("db.pool.size", 10)
        );
    }

    public ConnectionPool(String url, String user, String password, int taille) {
        this.url = url;
        this.user = user;
        this.password = password;
        this.pool = new ArrayBlockingQueue<>(Math.max(1, taille));
    }

    public Connection emprunter() throws SQLException {
        Connection conn = pool.poll();
        if (conn == null) {
            try {
                if (pool.remainingCapacity() == 0) {
                    conn = pool.poll(3, TimeUnit.SECONDS);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (conn == null || conn.isClosed() || !conn.isValid(2)) {
            return DriverManager.getConnection(url, user, password);
        }
        return conn;
    }

    public void restituer(Connection conn) {
        if (conn == null) {
            return;
        }
        try {
            if (!conn.getAutoCommit()) {
                conn.setAutoCommit(true);
            }
            if (!conn.isClosed() && pool.offer(conn)) {
                return;
            }
            conn.close();
        } catch (SQLException ignored) {
        }
    }
}
