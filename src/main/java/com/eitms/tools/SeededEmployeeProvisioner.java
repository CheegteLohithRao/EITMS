package com.eitms.tools;

import com.eitms.config.DatabaseConfig;
import org.mindrot.jbcrypt.BCrypt;

import java.io.Console;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SeededEmployeeProvisioner {
    private static final String DATABASE_NAME = "eitms_v2_validation";
    private static final String EMPLOYEE_EMAIL = "ops.employee@eitms.example.invalid";
    private static final Pattern LOCAL_VALIDATION_URL = Pattern.compile(
            "^jdbc:mysql://(?:localhost|127\\.0\\.0\\.1)(?::3306)?/"
                    + DATABASE_NAME + "(?:\\?.*)?$",
            Pattern.CASE_INSENSITIVE);
    private static final int BCRYPT_COST = 12;

    private SeededEmployeeProvisioner() {
    }

    public static void main(String[] args) throws IOException, SQLException {
        if (args.length > 1 || (args.length == 1 && !"--check-only".equals(args[0]))) {
            throw new IllegalArgumentException("Usage: SeededEmployeeProvisioner [--check-only]");
        }

        DatabaseConfig config = DatabaseConfig.load();
        if (!LOCAL_VALIDATION_URL.matcher(config.url()).matches()) {
            throw new IllegalArgumentException(
                    "Refusing to connect: provisioning is restricted to local eitms_v2_validation.");
        }

        try (Connection connection = DriverManager.getConnection(
                config.url(), config.username(), config.password())) {
            verifyTargetDatabase(connection);
            if (args.length == 1) {
                System.out.println("JDBC connection verified for eitms_v2_validation.");
                return;
            }
            provisionEmployee(connection, requireConsole());
        }
    }

    private static void verifyTargetDatabase(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT DATABASE()");
             ResultSet result = statement.executeQuery()) {
            if (!result.next() || !DATABASE_NAME.equalsIgnoreCase(result.getString(1))) {
                throw new SQLException("Connected schema is not eitms_v2_validation; refusing to continue.");
            }
        }
    }

    private static void provisionEmployee(Connection connection, Console console)
            throws SQLException {
        char[] password = console.readPassword("New password for the seeded EITMS employee (%s): ", EMPLOYEE_EMAIL);
        char[] confirmation = console.readPassword("Confirm the new employee password: ");
        if (password == null || confirmation == null) {
            clear(password, confirmation);
            throw new IllegalStateException("Password input was cancelled.");
        }

        try {
            if (!Arrays.equals(password, confirmation)) {
                throw new IllegalArgumentException("The password entries do not match.");
            }
            int passwordBytes = new String(password).getBytes(StandardCharsets.UTF_8).length;
            if (passwordBytes < 12 || passwordBytes > 72) {
                throw new IllegalArgumentException(
                        "Choose a password with at least 12 UTF-8 bytes and no more than BCrypt's 72-byte limit.");
            }

            connection.setAutoCommit(false);
            try {
                LockedAccount account = lockUnprovisionedEmployee(connection);
                verifyEmployeeRole(connection, account.userId(), account.homeDepartmentId());

                String hash = BCrypt.hashpw(new String(password), BCrypt.gensalt(BCRYPT_COST));
                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE users SET password_hash = ? "
                                + "WHERE user_id = ? AND account_status = 'ACTIVE' AND password_hash IS NULL")) {
                    update.setString(1, hash);
                    update.setLong(2, account.userId());
                    if (update.executeUpdate() != 1) {
                        throw new SQLException(
                                "The employee account was not provisioned; the account changed concurrently or is already provisioned.");
                    }
                }
                connection.commit();
                System.out.println("The seeded EITMS employee account was provisioned successfully.");
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } finally {
            clear(password, confirmation);
        }
    }

    private static LockedAccount lockUnprovisionedEmployee(Connection connection) throws SQLException {
        String sql = """
                SELECT user_id, home_department_id
                FROM users
                WHERE email = ? AND account_status = 'ACTIVE' AND password_hash IS NULL
                FOR UPDATE
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, EMPLOYEE_EMAIL.toLowerCase(Locale.ROOT));
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException(
                            "No active, unprovisioned seeded employee exists; no account was changed.");
                }
                long userId = result.getLong("user_id");
                long homeDepartmentId = result.getLong("home_department_id");
                if (result.wasNull() || homeDepartmentId <= 0) {
                    throw new SQLException("The seeded employee account does not have a valid home department.");
                }
                if (result.next()) {
                    throw new SQLException("The employee account lookup was ambiguous.");
                }
                return new LockedAccount(userId, homeDepartmentId);
            }
        }
    }

    private static void verifyEmployeeRole(Connection connection, long userId, long homeDepartmentId)
            throws SQLException {
        String sql = """
                SELECT 1
                FROM user_role_assignments
                WHERE user_id = ? AND role_code = 'EMPLOYEE'
                  AND revoked_at IS NULL AND assigned_at <= UTC_TIMESTAMP(6)
                  AND (valid_until IS NULL OR valid_until > UTC_TIMESTAMP(6))
                  AND ((scope_type = 'DEPARTMENT' AND department_id = ?)
                       OR (scope_type = 'ORGANIZATION' AND department_id IS NULL))
                LIMIT 1
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, homeDepartmentId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException(
                            "The seeded account does not have an active EMPLOYEE role for its home department.");
                }
            }
        }
    }

    private static Console requireConsole() {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException(
                    "No secure console is available. Run this utility from an interactive local terminal.");
        }
        return console;
    }

    private static void clear(char[] password, char[] confirmation) {
        if (password != null) {
            Arrays.fill(password, '\0');
        }
        if (confirmation != null) {
            Arrays.fill(confirmation, '\0');
        }
    }

    private static void rollback(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }

    private record LockedAccount(long userId, long homeDepartmentId) {
    }
}
