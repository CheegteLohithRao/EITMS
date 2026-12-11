package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.TechnicianDashboardStats;
import com.eitms.model.TechnicianQueueFilter;
import com.eitms.model.TechnicianQueueItem;
import com.eitms.model.TechnicianTicketDetails;
import com.eitms.model.TechnicianWorkLogEntry;
import com.eitms.model.TicketPage;
import com.eitms.security.AccessContext;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public final class TechnicianWorkflowDao {
    private static final int PAGE_SIZE = 10;
    private final DatabaseConnectionProvider connections;

    public TechnicianWorkflowDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public TechnicianDashboardStats dashboardStats(long userId, Set<Long> departments)
            throws SQLException {
        if (departments.isEmpty()) {
            return new TechnicianDashboardStats(0, 0, 0, 0, 0, 0, 0, 0);
        }
        String scope = activeAssignmentScope("a", departments);
        String sql = """
                SELECT
                    COALESCE(SUM(t.current_status = 'ASSIGNED' AND NOT %s), 0) AS newly_assigned,
                    COALESCE(SUM(t.current_status = 'ASSIGNED' AND %s), 0) AS accepted_awaiting_work,
                    COALESCE(SUM(t.current_status = 'IN_PROGRESS'), 0) AS in_progress,
                    COALESCE(SUM(t.current_status = 'ON_HOLD'), 0) AS on_hold,
                    COALESCE(SUM(t.current_status = 'PENDING_VERIFICATION'
                        AND (SELECT r.verification_status FROM ticket_resolutions r
                             WHERE r.ticket_id = t.ticket_id
                             ORDER BY r.resolved_at DESC, r.resolution_id DESC LIMIT 1) = 'PENDING'), 0)
                        AS resolved_awaiting_verification,
                    COALESCE(SUM(t.current_status IN
                        ('ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION','REOPENED')
                        AND t.priority_code = 'P1'), 0) AS critical_assignments,
                    COALESCE(SUM(t.current_status IN
                        ('ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION','REOPENED')
                        AND t.priority_code = 'P2'), 0) AS high_assignments,
                    COALESCE(SUM(t.current_status IN
                        ('ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION','REOPENED')
                        AND deadline.effective_deadline_at < UTC_TIMESTAMP(6)), 0) AS overdue
                FROM ticket_assignments a
                JOIN tickets t ON t.ticket_id = a.ticket_id
                LEFT JOIN ticket_sla_deadlines deadline ON deadline.ticket_id = t.ticket_id
                WHERE %s
                """.formatted(acceptedExpression("a"), acceptedExpression("a"), scope);
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindActiveScope(statement, userId, departments, 1);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return new TechnicianDashboardStats(
                        result.getLong("newly_assigned"),
                        result.getLong("accepted_awaiting_work"),
                        result.getLong("in_progress"),
                        result.getLong("on_hold"),
                        result.getLong("resolved_awaiting_verification"),
                        result.getLong("critical_assignments"),
                        result.getLong("high_assignments"),
                        result.getLong("overdue"));
            }
        }
    }

    public List<TechnicianWorkLogEntry> recentWorkActivity(long userId, Set<Long> departments)
            throws SQLException {
        if (departments.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT log.work_log_id, t.ticket_number, contributor.full_name AS contributor_name,
                       log.work_summary, log.started_at, log.ended_at, log.recorded_at
                FROM ticket_work_logs log
                JOIN ticket_work_responsibilities responsibility
                  ON responsibility.responsibility_id = log.responsibility_id
                 AND responsibility.ticket_id = log.ticket_id
                 AND responsibility.responsible_user_id = log.contributor_user_id
                JOIN ticket_assignments a
                  ON a.assignment_id = responsibility.assignment_id
                 AND a.ticket_id = responsibility.ticket_id
                JOIN tickets t ON t.ticket_id = log.ticket_id
                JOIN users contributor ON contributor.user_id = log.contributor_user_id
                WHERE log.contributor_user_id = ?
                  AND a.department_id IN (%s)
                  AND EXISTS (
                      SELECT 1 FROM user_role_assignments tech_role
                      WHERE tech_role.user_id = log.contributor_user_id
                        AND tech_role.role_code = 'TECHNICIAN'
                        AND tech_role.scope_type = 'DEPARTMENT'
                        AND tech_role.department_id = a.department_id
                        AND tech_role.revoked_at IS NULL
                        AND tech_role.assigned_at <= UTC_TIMESTAMP(6)
                        AND (tech_role.valid_until IS NULL OR tech_role.valid_until > UTC_TIMESTAMP(6))
                  )
                ORDER BY log.recorded_at DESC, log.work_log_id DESC
                LIMIT 8
                """.formatted(placeholders(departments.size()));
        List<TechnicianWorkLogEntry> entries = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            bindLongs(statement, departments.stream().sorted().toList(), 2);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    entries.add(workLog(result));
                }
            }
        }
        return List.copyOf(entries);
    }

    public TicketPage<TechnicianQueueItem> findQueue(long userId, Set<Long> departments,
                                                      TechnicianQueueFilter filter, int page)
            throws SQLException {
        if (departments.isEmpty()) {
            return new TicketPage<>(List.of(), 1, 1, 0);
        }
        List<Object> parameters = new ArrayList<>();
        StringBuilder where = new StringBuilder(activeAssignmentScope("a", departments));
        parameters.add(userId);
        parameters.addAll(departments.stream().sorted().toList());
        where.append(" AND t.current_status IN ('ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION','REOPENED')");
        if (!filter.ticketReference().isEmpty()) {
            where.append(" AND t.ticket_number LIKE ?");
            parameters.add("%" + filter.ticketReference() + "%");
        }
        if (!filter.status().isEmpty()) {
            where.append(" AND t.current_status = ?");
            parameters.add(filter.status());
        }
        if (!filter.priority().isEmpty()) {
            where.append(" AND t.priority_code = ?");
            parameters.add(filter.priority());
        }
        if (filter.assignedDate() != null) {
            where.append(" AND DATE(a.assigned_at) = ?");
            parameters.add(Date.valueOf(filter.assignedDate()));
        }
        if ("NEW".equals(filter.assignmentState())) {
            where.append(" AND NOT ").append(acceptedExpression("a"));
        } else if ("ACCEPTED".equals(filter.assignmentState())) {
            where.append(" AND ").append(acceptedExpression("a"));
        }
        if (Boolean.TRUE.equals(filter.overdue())) {
            where.append(" AND deadline.effective_deadline_at < UTC_TIMESTAMP(6)");
        } else if (Boolean.FALSE.equals(filter.overdue())) {
            where.append(" AND (deadline.effective_deadline_at IS NULL OR deadline.effective_deadline_at >= UTC_TIMESTAMP(6))");
        }

        String from = """
                FROM ticket_assignments a
                JOIN tickets t ON t.ticket_id = a.ticket_id
                JOIN ticket_revisions rev
                  ON rev.ticket_id = t.ticket_id
                 AND rev.revision_number = (
                     SELECT MAX(latest.revision_number)
                     FROM ticket_revisions latest
                     WHERE latest.ticket_id = t.ticket_id
                 )
                JOIN ticket_request_types rt ON rt.request_type_id = t.request_type_id
                JOIN departments requesting ON requesting.department_id = t.requesting_department_id
                LEFT JOIN ticket_sla_deadlines deadline ON deadline.ticket_id = t.ticket_id
                WHERE %s
                """.formatted(where);
        long total;
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) " + from)) {
            bindObjects(statement, parameters, 1);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                total = result.getLong(1);
            }
        }

        int totalPages = Math.max(1, (int) Math.ceil((double) total / PAGE_SIZE));
        int currentPage = Math.max(1, Math.min(page, totalPages));
        int offset = (currentPage - 1) * PAGE_SIZE;
        String select = ("""
                SELECT t.ticket_id, t.ticket_number, rev.subject,
                       requesting.department_name AS requesting_department,
                       t.priority_code, t.classification_code, rt.type_name,
                       a.assigned_at, t.current_status, deadline.effective_deadline_at AS sla_deadline,
                       TIMESTAMPDIFF(SECOND, UTC_TIMESTAMP(6), deadline.effective_deadline_at) AS seconds_remaining,
                       %s AS accepted
                """ + from + """
                ORDER BY FIELD(t.priority_code, 'P1','P2','P3','P4'),
                         deadline.effective_deadline_at IS NULL,
                         deadline.effective_deadline_at ASC, a.assigned_at DESC, t.ticket_id DESC
                LIMIT ? OFFSET ?
                """).formatted(acceptedExpression("a"));
        List<TechnicianQueueItem> items = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(select)) {
            int index = bindObjects(statement, parameters, 1);
            statement.setInt(index++, PAGE_SIZE);
            statement.setInt(index, offset);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    long remaining = result.getLong("seconds_remaining");
                    Long secondsRemaining = result.wasNull() ? null : remaining;
                    items.add(new TechnicianQueueItem(
                            result.getLong("ticket_id"),
                            result.getString("ticket_number"),
                            result.getString("subject"),
                            result.getString("requesting_department"),
                            result.getString("priority_code"),
                            result.getString("classification_code"),
                            result.getString("type_name"),
                            result.getTimestamp("assigned_at"),
                            result.getString("current_status"),
                            result.getTimestamp("sla_deadline"),
                            secondsRemaining,
                            result.getBoolean("accepted")));
                }
            }
        }
        return new TicketPage<>(items, currentPage, totalPages, total);
    }

    public TechnicianTicketDetails findDetails(long ticketId, long userId, AccessContext access)
            throws SQLException {
        long departmentId;
        long requesterUserId;
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT receiving_department_id, requester_user_id FROM tickets WHERE ticket_id = ?")) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                departmentId = result.getLong(1);
                requesterUserId = result.getLong(2);
            }
        }
        boolean hodView = access.departmentsForRole("HOD").contains(departmentId);
        boolean technicianView = access.departmentsForRole("TECHNICIAN").contains(departmentId)
                && hasAssignmentHistory(ticketId, userId, departmentId);
        boolean requesterView = requesterUserId == userId;
        if (!hodView && !technicianView && !requesterView) {
            return null;
        }

        List<TechnicianTicketDetails.AssignmentHistory> assignments = assignmentHistory(ticketId);
        TechnicianTicketDetails.AssignmentHistory current = assignments.stream()
                .filter(assignment -> assignment.getEndedAt() == null)
                .findFirst().orElse(null);
        boolean currentForUser = current != null
                && current.getAssignmentId() > 0
                && currentAssigneeId(ticketId, current.getAssignmentId()) == userId
                && access.departmentsForRole("TECHNICIAN").contains(departmentId);
        boolean workerScopedView = technicianView && !hodView && !requesterView;
        List<TechnicianWorkLogEntry> logs = workLogs(ticketId, workerScopedView ? userId : null);
        List<TechnicianTicketDetails.HoldInterval> holds = holdIntervals(ticketId);
        List<TechnicianTicketDetails.Resolution> resolutions = resolutions(ticketId);
        return new TechnicianTicketDetails(
                currentForUser,
                current == null ? null : current.getAssignmentId(),
                current == null ? null : current.getAssigneeName(),
                current == null ? null : current.getAssignedAt(),
                current != null && current.getAcceptedAt() != null,
                current == null ? null : current.getAcceptedAt(),
                current == null ? null : current.getWorkStartedAt(),
                assignments, logs, holds, resolutions);
    }

    public LockedAssignment lockCurrentAssignment(Connection connection, long ticketId,
                                                  long assignmentId)
            throws SQLException {
        String sql = """
                SELECT assignment_id, ticket_id, assignee_user_id, assigned_by_user_id,
                       department_id, assigned_at, ended_at, current_status, requester_user_id
                FROM ticket_assignments
                JOIN tickets USING (ticket_id)
                WHERE ticket_assignments.assignment_id = ?
                  AND ticket_assignments.ticket_id = ?
                  AND ticket_assignments.ended_at IS NULL
                FOR UPDATE
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, assignmentId);
            statement.setLong(2, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                return new LockedAssignment(
                        result.getLong("assignment_id"),
                        result.getLong("ticket_id"),
                        result.getLong("assignee_user_id"),
                        result.getLong("assigned_by_user_id"),
                        result.getLong("department_id"),
                        result.getString("current_status"),
                        result.getLong("requester_user_id"));
            }
        }
    }

    public boolean isAccepted(Connection connection, long ticketId, long assignmentId)
            throws SQLException {
        return assignmentEventExists(connection, ticketId, assignmentId,
                "TECHNICIAN_ASSIGNMENT_ACCEPTED");
    }

    public boolean isWorkStarted(Connection connection, long ticketId, long assignmentId)
            throws SQLException {
        return assignmentEventExists(connection, ticketId, assignmentId,
                "TECHNICIAN_WORK_STARTED");
    }

    public void insertHistory(Connection connection, long ticketId, long actorId, String eventCode,
                              String previousStatus, String newStatus, String reason,
                              long assignmentId, Long detailId, Instant happenedAt)
            throws SQLException {
        String sql = """
                INSERT INTO ticket_status_history
                    (ticket_id, actor_user_id, event_code, previous_status, new_status,
                     reason, event_data, happened_at)
                VALUES (?, ?, ?, ?, ?, ?, JSON_OBJECT('assignmentId', ?, 'detailId', ?), ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, actorId);
            statement.setString(3, eventCode);
            statement.setString(4, previousStatus);
            statement.setString(5, newStatus);
            setNullableText(statement, 6, reason);
            statement.setLong(7, assignmentId);
            if (detailId == null) {
                statement.setNull(8, Types.BIGINT);
            } else {
                statement.setLong(8, detailId);
            }
            statement.setTimestamp(9, Timestamp.from(happenedAt));
            statement.executeUpdate();
        }
    }

    public void insertAudit(Connection connection, long actorId, long ticketId, String eventCode,
                            String previousStatus, String newStatus, String reason,
                            long assignmentId, Instant happenedAt) throws SQLException {
        String sql = """
                INSERT INTO system_audit_events
                    (actor_user_id, event_code, entity_type, entity_id,
                     previous_value, new_value, remarks, happened_at)
                VALUES (?, ?, 'TICKET', ?,
                        JSON_OBJECT('status', ?, 'assignmentId', ?),
                        JSON_OBJECT('status', ?, 'assignmentId', ?), ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setString(2, eventCode);
            statement.setLong(3, ticketId);
            statement.setString(4, previousStatus);
            statement.setLong(5, assignmentId);
            statement.setString(6, newStatus);
            statement.setLong(7, assignmentId);
            setNullableText(statement, 8, reason);
            statement.setTimestamp(9, Timestamp.from(happenedAt));
            statement.executeUpdate();
        }
    }

    public void insertNotification(Connection connection, long recipientId, long ticketId,
                                   String type, String title, String message, Instant happenedAt)
            throws SQLException {
        String sql = """
                INSERT INTO notifications
                    (recipient_user_id, ticket_id, notification_type, title, message, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, recipientId);
            statement.setLong(2, ticketId);
            statement.setString(3, type);
            statement.setString(4, title);
            statement.setString(5, message);
            statement.setTimestamp(6, Timestamp.from(happenedAt));
            statement.executeUpdate();
        }
    }

    public Long findActiveDepartmentHead(Connection connection, long departmentId)
            throws SQLException {
        String sql = """
                SELECT ura.user_id
                FROM user_role_assignments ura
                JOIN users u ON u.user_id = ura.user_id
                WHERE ura.role_code = 'HOD'
                  AND ura.scope_type = 'DEPARTMENT'
                  AND ura.department_id = ?
                  AND ura.revoked_at IS NULL
                  AND ura.assigned_at <= UTC_TIMESTAMP(6)
                  AND (ura.valid_until IS NULL OR ura.valid_until > UTC_TIMESTAMP(6))
                  AND u.account_status = 'ACTIVE'
                LIMIT 2
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, departmentId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                long headId = result.getLong(1);
                if (result.next()) {
                    throw new SQLException("More than one active HoD is configured for the receiving department.");
                }
                return headId;
            }
        }
    }

    public void updateTicketStatus(Connection connection, long ticketId,
                                   String status, Instant updatedAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE tickets SET current_status = ?, updated_at = ? WHERE ticket_id = ?")) {
            statement.setString(1, status);
            statement.setTimestamp(2, Timestamp.from(updatedAt));
            statement.setLong(3, ticketId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Ticket state update did not affect exactly one row.");
            }
        }
    }

    public boolean hasOpenHoldInterval(Connection connection, long ticketId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM ticket_wait_intervals WHERE ticket_id = ? AND wait_type = 'ON_HOLD' AND ended_at IS NULL LIMIT 1")) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public void insertHoldInterval(Connection connection, long ticketId, String reason,
                                   Instant startedAt) throws SQLException {
        String sql = """
                INSERT INTO ticket_wait_intervals
                    (ticket_id, wait_type, started_at, reason, sla_qualifies)
                VALUES (?, 'ON_HOLD', ?, ?, FALSE)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setTimestamp(2, Timestamp.from(startedAt));
            statement.setString(3, reason);
            statement.executeUpdate();
        }
    }

    public void closeHoldInterval(Connection connection, long ticketId, String resumeRemark,
                                  Instant endedAt) throws SQLException {
        String sql = """
                UPDATE ticket_wait_intervals
                SET ended_at = ?
                WHERE ticket_id = ? AND wait_type = 'ON_HOLD' AND ended_at IS NULL
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setTimestamp(1, Timestamp.from(endedAt));
            statement.setLong(2, ticketId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("The active hold interval could not be closed exactly once.");
            }
        }
    }

    public long ensureResponsibility(Connection connection, long ticketId, long assignmentId,
                                    long actorId, Instant recordedAt) throws SQLException {
        String select = """
                SELECT responsibility_id
                FROM ticket_work_responsibilities
                WHERE ticket_id = ? AND assignment_id = ? AND responsible_user_id = ?
                ORDER BY responsibility_id
                LIMIT 1
                FOR UPDATE
                """;
        try (PreparedStatement statement = connection.prepareStatement(select)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, assignmentId);
            statement.setLong(3, actorId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getLong(1);
                }
            }
        }
        String insert = """
                INSERT INTO ticket_work_responsibilities
                    (ticket_id, assignment_id, responsible_user_id, responsibility_title,
                     responsibility_details, recorded_by_user_id, recorded_at)
                VALUES (?, ?, ?, 'Primary assigned ticket work', NULL, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(insert, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, assignmentId);
            statement.setLong(3, actorId);
            statement.setLong(4, actorId);
            statement.setTimestamp(5, Timestamp.from(recordedAt));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The work responsibility could not be recorded.");
                }
                return keys.getLong(1);
            }
        }
    }

    public long insertWorkLog(Connection connection, long ticketId, long responsibilityId,
                              long actorId, String workSummary, Instant startedAt,
                              Instant endedAt, Instant recordedAt) throws SQLException {
        String sql = """
                INSERT INTO ticket_work_logs
                    (ticket_id, responsibility_id, contributor_user_id,
                     started_at, ended_at, work_summary, recorded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, responsibilityId);
            statement.setLong(3, actorId);
            statement.setTimestamp(4, Timestamp.from(startedAt));
            statement.setTimestamp(5, Timestamp.from(endedAt));
            statement.setString(6, workSummary);
            statement.setTimestamp(7, Timestamp.from(recordedAt));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The work log could not be recorded.");
                }
                return keys.getLong(1);
            }
        }
    }

    public long insertResolution(Connection connection, long ticketId, long assignmentId,
                                 long actorId, String resolutionSummary, Instant resolvedAt)
            throws SQLException {
        String sql = """
                INSERT INTO ticket_resolutions
                    (ticket_id, assignment_id, resolved_by_user_id, resolution_summary,
                     resolved_at, verification_status)
                VALUES (?, ?, ?, ?, ?, 'PENDING')
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, assignmentId);
            statement.setLong(3, actorId);
            statement.setString(4, resolutionSummary);
            statement.setTimestamp(5, Timestamp.from(resolvedAt));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The resolution record could not be created.");
                }
                return keys.getLong(1);
            }
        }
    }

    private boolean hasAssignmentHistory(long ticketId, long userId, long departmentId)
            throws SQLException {
        String sql = """
                SELECT 1
                FROM ticket_assignments a
                WHERE a.ticket_id = ? AND a.assignee_user_id = ? AND a.department_id = ?
                  AND EXISTS (
                      SELECT 1 FROM user_role_assignments ura
                      WHERE ura.user_id = ? AND ura.role_code = 'TECHNICIAN'
                        AND ura.scope_type = 'DEPARTMENT' AND ura.department_id = a.department_id
                        AND ura.revoked_at IS NULL AND ura.assigned_at <= UTC_TIMESTAMP(6)
                        AND (ura.valid_until IS NULL OR ura.valid_until > UTC_TIMESTAMP(6))
                  )
                LIMIT 1
                """;
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, userId);
            statement.setLong(3, departmentId);
            statement.setLong(4, userId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private long currentAssigneeId(long ticketId, long assignmentId) throws SQLException {
        String sql = "SELECT assignee_user_id FROM ticket_assignments WHERE ticket_id = ? AND assignment_id = ?";
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, assignmentId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong(1) : -1;
            }
        }
    }

    private List<TechnicianTicketDetails.AssignmentHistory> assignmentHistory(long ticketId)
            throws SQLException {
        String sql = """
                SELECT a.assignment_id, assignee.full_name AS assignee_name,
                       assigner.full_name AS assigned_by_name, a.assigned_at, a.ended_at,
                       a.assignment_reason,
                       (SELECT MIN(h.happened_at) FROM ticket_status_history h
                        WHERE h.ticket_id = a.ticket_id
                          AND h.event_code = 'TECHNICIAN_ASSIGNMENT_ACCEPTED'
                          AND JSON_UNQUOTE(JSON_EXTRACT(h.event_data, '$.assignmentId')) =
                              CAST(a.assignment_id AS CHAR)) AS accepted_at,
                       (SELECT MIN(h.happened_at) FROM ticket_status_history h
                        WHERE h.ticket_id = a.ticket_id
                          AND h.event_code = 'TECHNICIAN_WORK_STARTED'
                          AND JSON_UNQUOTE(JSON_EXTRACT(h.event_data, '$.assignmentId')) =
                              CAST(a.assignment_id AS CHAR)) AS work_started_at
                FROM ticket_assignments a
                JOIN users assignee ON assignee.user_id = a.assignee_user_id
                JOIN users assigner ON assigner.user_id = a.assigned_by_user_id
                WHERE a.ticket_id = ?
                ORDER BY a.assigned_at, a.assignment_id
                """;
        List<TechnicianTicketDetails.AssignmentHistory> entries = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    entries.add(new TechnicianTicketDetails.AssignmentHistory(
                            result.getLong("assignment_id"),
                            result.getString("assignee_name"),
                            result.getString("assigned_by_name"),
                            result.getTimestamp("assigned_at"),
                            result.getTimestamp("ended_at"),
                            result.getString("assignment_reason"),
                            result.getTimestamp("accepted_at"),
                            result.getTimestamp("work_started_at")));
                }
            }
        }
        return List.copyOf(entries);
    }

    private List<TechnicianWorkLogEntry> workLogs(long ticketId, Long contributorId)
            throws SQLException {
        String sql = """
                SELECT log.work_log_id, t.ticket_number, contributor.full_name AS contributor_name,
                       log.work_summary, log.started_at, log.ended_at, log.recorded_at
                FROM ticket_work_logs log
                JOIN tickets t ON t.ticket_id = log.ticket_id
                JOIN users contributor ON contributor.user_id = log.contributor_user_id
                WHERE log.ticket_id = ?
                """ + (contributorId == null ? "" : " AND log.contributor_user_id = ? ")
                + " ORDER BY log.started_at, log.work_log_id";
        List<TechnicianWorkLogEntry> entries = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            if (contributorId != null) {
                statement.setLong(2, contributorId);
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    entries.add(workLog(result));
                }
            }
        }
        return List.copyOf(entries);
    }

    private List<TechnicianTicketDetails.HoldInterval> holdIntervals(long ticketId)
            throws SQLException {
        String sql = """
                SELECT started_at, ended_at, reason
                FROM ticket_wait_intervals
                WHERE ticket_id = ? AND wait_type = 'ON_HOLD'
                ORDER BY started_at, wait_interval_id
                """;
        List<TechnicianTicketDetails.HoldInterval> entries = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    entries.add(new TechnicianTicketDetails.HoldInterval(
                            result.getTimestamp("started_at"),
                            result.getTimestamp("ended_at"),
                            result.getString("reason")));
                }
            }
        }
        return List.copyOf(entries);
    }

    private List<TechnicianTicketDetails.Resolution> resolutions(long ticketId)
            throws SQLException {
        String sql = """
                SELECT resolver.full_name AS technician_name, resolution.resolution_summary,
                       resolution.resolved_at, resolution.verification_status,
                       verifier.full_name AS verifier_name, resolution.verified_at,
                       resolution.verification_remarks
                FROM ticket_resolutions resolution
                JOIN users resolver ON resolver.user_id = resolution.resolved_by_user_id
                LEFT JOIN users verifier ON verifier.user_id = resolution.verified_by_user_id
                WHERE resolution.ticket_id = ?
                ORDER BY resolution.resolved_at, resolution.resolution_id
                """;
        List<TechnicianTicketDetails.Resolution> entries = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    entries.add(new TechnicianTicketDetails.Resolution(
                            result.getString("technician_name"),
                            result.getString("resolution_summary"),
                            result.getTimestamp("resolved_at"),
                            result.getString("verification_status"),
                            result.getString("verifier_name"),
                            result.getTimestamp("verified_at"),
                            result.getString("verification_remarks")));
                }
            }
        }
        return List.copyOf(entries);
    }

    private static TechnicianWorkLogEntry workLog(ResultSet result) throws SQLException {
        return new TechnicianWorkLogEntry(
                result.getLong("work_log_id"),
                result.getString("ticket_number"),
                result.getString("contributor_name"),
                result.getString("work_summary"),
                result.getTimestamp("started_at"),
                result.getTimestamp("ended_at"),
                result.getTimestamp("recorded_at"));
    }

    private static boolean assignmentEventExists(Connection connection, long ticketId,
                                                 long assignmentId, String eventCode)
            throws SQLException {
        String sql = """
                SELECT 1 FROM ticket_status_history
                WHERE ticket_id = ? AND event_code = ?
                  AND JSON_UNQUOTE(JSON_EXTRACT(event_data, '$.assignmentId')) = CAST(? AS CHAR)
                LIMIT 1
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setString(2, eventCode);
            statement.setLong(3, assignmentId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private static String acceptedExpression(String alias) {
        return """
                EXISTS (SELECT 1 FROM ticket_status_history accepted
                        WHERE accepted.ticket_id = %s.ticket_id
                          AND accepted.event_code = 'TECHNICIAN_ASSIGNMENT_ACCEPTED'
                          AND JSON_UNQUOTE(JSON_EXTRACT(accepted.event_data, '$.assignmentId')) =
                              CAST(%s.assignment_id AS CHAR))
                """.formatted(alias, alias);
    }

    private static String activeAssignmentScope(String alias, Set<Long> departments) {
        return alias + ".assignee_user_id = ? AND " + alias + ".ended_at IS NULL AND "
                + alias + ".department_id IN (" + placeholders(departments.size()) + ") "
                + "AND EXISTS (SELECT 1 FROM user_role_assignments tech_role "
                + "WHERE tech_role.user_id = " + alias + ".assignee_user_id "
                + "AND tech_role.role_code = 'TECHNICIAN' "
                + "AND tech_role.scope_type = 'DEPARTMENT' "
                + "AND tech_role.department_id = " + alias + ".department_id "
                + "AND tech_role.revoked_at IS NULL "
                + "AND tech_role.assigned_at <= UTC_TIMESTAMP(6) "
                + "AND (tech_role.valid_until IS NULL OR tech_role.valid_until > UTC_TIMESTAMP(6)))";
    }

    private static int bindActiveScope(PreparedStatement statement, long userId,
                                       Set<Long> departments, int startIndex) throws SQLException {
        statement.setLong(startIndex++, userId);
        return bindLongs(statement, departments.stream().sorted().toList(), startIndex);
    }

    private static int bindLongs(PreparedStatement statement, List<Long> values, int startIndex)
            throws SQLException {
        int index = startIndex;
        for (Long value : values) {
            statement.setLong(index++, value);
        }
        return index;
    }

    private static int bindObjects(PreparedStatement statement, List<Object> values, int startIndex)
            throws SQLException {
        int index = startIndex;
        for (Object value : values) {
            if (value instanceof Long longValue) {
                statement.setLong(index++, longValue);
            } else if (value instanceof Date date) {
                statement.setDate(index++, date);
            } else {
                statement.setString(index++, String.valueOf(value));
            }
        }
        return index;
    }

    private static void setNullableText(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null || value.isBlank()) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, value.trim());
        }
    }

    private static String placeholders(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    public record LockedAssignment(long assignmentId, long ticketId, long assigneeUserId,
                                   long assignedByUserId, long departmentId, String currentStatus,
                                   long requesterUserId) {
    }
}
