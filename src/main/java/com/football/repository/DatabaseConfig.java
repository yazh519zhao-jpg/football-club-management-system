package com.football.repository;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Loads Google Cloud SQL (PostgreSQL JDBC) connection settings from environment variables,
 * external ./db.properties, or classpath /db.properties.
 */
public final class DatabaseConfig {

    private static final Path LOCAL_PROPERTIES_PATH = Path.of("db.properties");
    private static final String CLASSPATH_PROPERTIES = "/db.properties";

    private static String dbUrl = "";
    private static String dbUser = "";
    private static String dbPassword = "";
    private static boolean configured = false;

    static {
        reloadConfig();
    }

    private DatabaseConfig() {
    }

    /**
     * Loads or reloads database properties with priority:
     * 1. Environment variables (FOOTBALL_DB_URL, FOOTBALL_DB_USER, FOOTBALL_DB_PASSWORD)
     * 2. Local ./db.properties file in working directory
     * 3. Classpath /db.properties resource
     */
    public static synchronized void reloadConfig() {
        Properties props = new Properties();

        // Load classpath resource first (lowest file priority)
        try (InputStream cpStream = DatabaseConfig.class.getResourceAsStream(CLASSPATH_PROPERTIES)) {
            if (cpStream != null) {
                props.load(cpStream);
            }
        } catch (IOException ignored) {
            // Optional resource
        }

        // Override with local ./db.properties if present
        if (Files.exists(LOCAL_PROPERTIES_PATH)) {
            try (InputStream fileStream = new FileInputStream(LOCAL_PROPERTIES_PATH.toFile())) {
                props.load(fileStream);
            } catch (IOException ignored) {
                // Fall back to classpath properties
            }
        }

        String envUrl = System.getenv("FOOTBALL_DB_URL");
        String envUser = System.getenv("FOOTBALL_DB_USER");
        String envPass = System.getenv("FOOTBALL_DB_PASSWORD");

        dbUrl = (envUrl != null && !envUrl.isBlank()) ? envUrl.trim() : props.getProperty("db.url", "").trim();
        dbUser = (envUser != null && !envUser.isBlank()) ? envUser.trim() : props.getProperty("db.user", "").trim();
        dbPassword = (envPass != null) ? envPass : props.getProperty("db.password", "");
        configured = !dbUrl.isBlank() && !dbUser.isBlank();
    }

    public static String getDbUrl() {
        return dbUrl;
    }

    public static String getDbUser() {
        return dbUser;
    }

    public static String getDbPassword() {
        return dbPassword;
    }

    public static boolean isConfigured() {
        return configured;
    }

    /**
     * Opens a PostgreSQL JDBC connection with fast login/socket timeouts so offline fallback stays responsive.
     */
    public static Connection getConnection() throws SQLException {
        if (!configured) {
            throw new SQLException("Database configuration is missing. Create db.properties from db.properties.example.");
        }
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("PostgreSQL JDBC Driver not found on classpath.", e);
        }

        DriverManager.setLoginTimeout(5);
        Properties connProps = new Properties();
        connProps.setProperty("user", dbUser);
        connProps.setProperty("password", dbPassword);
        connProps.setProperty("connectTimeout", "5");
        connProps.setProperty("socketTimeout", "10");
        return DriverManager.getConnection(dbUrl, connProps);
    }
}
