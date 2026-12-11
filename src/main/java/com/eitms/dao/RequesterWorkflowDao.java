package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;

public final class RequesterWorkflowDao {
    private final DatabaseConnectionProvider connections;

    public RequesterWorkflowDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public LockedResolution lockLatestPendingResolution(Connection connection, long ticketId)
            throws SQLException {
        String sql = """
                SELECT resolution_id, assignment_id, resolved_by_user_id, resolution_summary,
                       resolved_at, verification_status
                FROM ticket_resolutions
                WHERE ticket_id = ?
                ORDER BY resolved_at DESC, resolution_id DESC
                LIMIT 1
                FOR UPDATE
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return new LockedResolution(
                        result.getLong("resolution_id"),
                        result.getLong("assignment_id"),
                        result.getLong("resolved_by_user_id"),
                        result.getString("resolution_summary"),
                        result.getTimestamp("resolved_at").toInstant(),
                        result.getString("verification_status"));
            }
        }
    }

    public void verifyResolution(Connection connection, long resolutionId, long requesterId,
                                 String verificationStatus, String remarks, Instant verifiedAt)
            throws SQLException {
        String sql = """
                UPDATE ticket_resolutions
                SET verification_status = ?, verified_by_user_id = ?, verified_at = ?,
                    verification_remarks = ?
                WHERE resolution_id = ? AND verification_status = 'PENDING'
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, verificationStatus);
            statement.setLong(2, requesterId);
            statement.setTimestamp(3, Timestamp.from(verifiedAt));
            if (remarks == null || remarks.isBlank()) {
                statement.setNull(4, Types.VARCHAR);
            } else {
                statement.setString(4, remarks.trim());
            }
            statement.setLong(5, resolutionId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("The resolution is no longer pending verification.");
            }
        }
    }

    public ActiveAssignment findActiveAssignment(Connection connection, long ticketId)
            throws SQLException {
        String sql = """
                SELECT assignment_id, assignee_user_id, department_id
                FROM ticket_assignments
                WHERE ticket_id = ? AND ended_at IS NULL
                ORDER BY assigned_at DESC, assignment_id DESC
                LIMIT 1
                FOR UPDATE
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return new ActiveAssignment(
                        result.getLong("assignment_id"),
                        result.getLong("assignee_user_id"),
                        result.getLong("department_id"));
            }
        }
    }

    public boolean isRequester(Connection connection, long ticketId, long requesterId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM tickets WHERE ticket_id = ? AND requester_user_id = ?")) {
            statement.setLong(1, ticketId);
            statement.setLong(2, requesterId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public boolean isRequester(long ticketId, long requesterId) throws SQLException {
        try (Connection connection = connections.getConnection()) {
            return isRequester(connection, ticketId, requesterId);
        }
    }

    public record LockedResolution(long resolutionId, long assignmentId, long resolvedByUserId,
                                   String resolutionSummary, Instant resolvedAt,
                                   String verificationStatus) {
    }

    public record ActiveAssignment(long assignmentId, long assigneeUserId, long departmentId) {
    }
}
