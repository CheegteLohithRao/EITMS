package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.security.AccessContext;
import com.eitms.security.PermissionGrant;
import com.eitms.security.RoleAssignment;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AccountDao {
    private final DatabaseConnectionProvider connections;

    public AccountDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public Optional<LoginAccount> findForLogin(String email) throws SQLException {
        String sql = """
                SELECT u.user_id, u.home_department_id, u.full_name, u.email,
                       d.department_name, u.password_hash, u.account_status
                FROM users u
                LEFT JOIN departments d ON d.department_id = u.home_department_id
                WHERE u.email = ?
                """;
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(new LoginAccount(
                        readUser(result),
                        result.getString("password_hash"),
                        result.getString("account_status")));
            }
        }
    }

    public Optional<SessionUser> findActiveUser(long userId) throws SQLException {
        String sql = """
                SELECT u.user_id, u.home_department_id, u.full_name, u.email, d.department_name
                FROM users u
                LEFT JOIN departments d ON d.department_id = u.home_department_id
                WHERE u.user_id = ? AND u.account_status = 'ACTIVE'
                """;
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(readUser(result)) : Optional.empty();
            }
        }
    }

    public AccessContext loadAccessContext(long userId) throws SQLException {
        List<RoleAssignment> roles = new ArrayList<>();
        List<PermissionGrant> permissions = new ArrayList<>();

        String roleSql = """
                SELECT role_assignment_id, role_code, scope_type, department_id
                FROM user_role_assignments
                WHERE user_id = ? AND revoked_at IS NULL
                  AND assigned_at <= UTC_TIMESTAMP(6)
                  AND (valid_until IS NULL OR valid_until > UTC_TIMESTAMP(6))
                """;
        String permissionSql = """
                SELECT permission_code, scope_type, department_id
                FROM permission_grants
                WHERE user_id = ? AND revoked_at IS NULL
                  AND granted_at <= UTC_TIMESTAMP(6)
                  AND (valid_until IS NULL OR valid_until > UTC_TIMESTAMP(6))
                """;

        try (Connection connection = connections.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(roleSql)) {
                statement.setLong(1, userId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        roles.add(new RoleAssignment(
                                result.getLong("role_assignment_id"),
                                result.getString("role_code"),
                                result.getString("scope_type"),
                                nullableLong(result, "department_id")));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(permissionSql)) {
                statement.setLong(1, userId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        permissions.add(new PermissionGrant(
                                result.getString("permission_code"),
                                result.getString("scope_type"),
                                nullableLong(result, "department_id")));
                    }
                }
            }
        }
        return new AccessContext(roles, permissions);
    }

    private static SessionUser readUser(ResultSet result) throws SQLException {
        return new SessionUser(
                result.getLong("user_id"),
                nullableLong(result, "home_department_id"),
                result.getString("full_name"),
                result.getString("email"),
                result.getString("department_name"));
    }

    private static Long nullableLong(ResultSet result, String column) throws SQLException {
        long value = result.getLong(column);
        return result.wasNull() ? null : value;
    }

    public record LoginAccount(SessionUser user, String passwordHash, String accountStatus) {
    }
}
