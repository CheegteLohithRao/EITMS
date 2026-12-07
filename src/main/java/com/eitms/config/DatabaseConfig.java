package com.eitms.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record DatabaseConfig(String url, String username, String password, Path sourcePath) {
    public static final String CONFIG_ENV = "EITMS_DB_PROPERTIES";
    public static final String CONFIG_PROPERTY = "eitms.db.properties";

    public static DatabaseConfig load() throws IOException {
        String configuredPath = System.getProperty(CONFIG_PROPERTY);
        if (configuredPath == null || configuredPath.isBlank()) {
            configuredPath = System.getenv(CONFIG_ENV);
        }

        Path path = configuredPath == null || configuredPath.isBlank()
                ? Path.of(System.getProperty("user.home"), ".eitms", "db.properties")
                : Path.of(configuredPath).toAbsolutePath().normalize();

        if (!Files.isRegularFile(path)) {
            throw new IOException("Database properties file is not present at " + path
                    + ". Set " + CONFIG_ENV + " or copy db.properties.example to that location.");
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        }

        String url = required(properties, "db.url", path);
        String username = required(properties, "db.username", path);
        String password = required(properties, "db.password", path);
        if (!url.startsWith("jdbc:mysql://")) {
            throw new IOException("db.url in " + path + " must use the MySQL JDBC scheme.");
        }
        return new DatabaseConfig(url, username, password, path);
    }

    private static String required(Properties properties, String key, Path path) throws IOException {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()
                || value.startsWith("REPLACE_WITH_")) {
            throw new IOException("Set " + key + " in the external database properties file " + path + ".");
        }
        return value.trim();
    }
}
