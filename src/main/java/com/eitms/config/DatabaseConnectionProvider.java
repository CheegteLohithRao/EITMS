package com.eitms.config;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DatabaseConnectionProvider {
    private static final Logger LOGGER = Logger.getLogger(DatabaseConnectionProvider.class.getName());
    private static final String MYSQL_DRIVER = "com.mysql.cj.jdbc.Driver";

    private final DatabaseConfig config;
    private final String configurationProblem;

    private DatabaseConnectionProvider(DatabaseConfig config, String configurationProblem) {
        this.config = config;
        this.configurationProblem = configurationProblem;
    }

    public static DatabaseConnectionProvider fromEnvironment() {
        try {
            return new DatabaseConnectionProvider(DatabaseConfig.load(), null);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.log(Level.WARNING, "Database configuration is unavailable: {0}", exception.getMessage());
            return new DatabaseConnectionProvider(null, exception.getMessage());
        }
    }

    public Connection getConnection() throws SQLException {
        if (config == null) {
            throw new SQLException("Database configuration is unavailable. " + configurationProblem);
        }
        try {
            Class.forName(MYSQL_DRIVER, true, DatabaseConnectionProvider.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            throw new SQLException("The MySQL JDBC driver is not available to the application.", exception);
        }
        Connection connection = DriverManager.getConnection(
                config.url(), config.username(), config.password());
        try (Statement statement = connection.createStatement()) {
            statement.execute("SET time_zone = '+00:00'");
            return connection;
        } catch (SQLException exception) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                exception.addSuppressed(closeFailure);
            }
            throw exception;
        }
    }

    public boolean isConfigured() {
        return config != null;
    }
}
