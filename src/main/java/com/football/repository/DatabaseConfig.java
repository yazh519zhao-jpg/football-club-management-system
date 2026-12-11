package com.football.repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Database configuration placeholder for future PostgreSQL / Google Cloud SQL integration.
 * By default, USE_DATABASE is false so the application runs immediately using in-memory DataStore.
 * To enable Cloud SQL later, add the postgresql JDBC driver to pom.xml and configure environment variables.
 */
public class DatabaseConfig {

    private static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/football_club";
    private static final String DEFAULT_USER = "postgres";
    private static final String DEFAULT_PASSWORD = "";

    private static boolean useDatabase = false;

    private DatabaseConfig() {
        // Utility class
    }

    public static String getDbUrl() {
        String envUrl = System.getenv("FOOTBALL_DB_URL");
        return (envUrl != null && !envUrl.isBlank()) ? envUrl : DEFAULT_URL;
    }

    public static String getDbUser() {
        String envUser = System.getenv("FOOTBALL_DB_USER");
        return (envUser != null && !envUser.isBlank()) ? envUser : DEFAULT_USER;
    }

    public static String getDbPassword() {
        String envPass = System.getenv("FOOTBALL_DB_PASSWORD");
        return (envPass != null) ? envPass : DEFAULT_PASSWORD;
    }

    public static boolean isUseDatabase() {
        return useDatabase;
    }

    public static void setUseDatabase(boolean enabled) {
        useDatabase = enabled;
    }

    /**
     * Opens a JDBC connection to the configured PostgreSQL / Google Cloud SQL instance.
     */
    public static Connection getConnection() throws SQLException {
        if (!useDatabase) {
            throw new IllegalStateException("Database mode is disabled. Enable DatabaseConfig.setUseDatabase(true) first.");
        }
        return DriverManager.getConnection(getDbUrl(), getDbUser(), getDbPassword());
    }
}
