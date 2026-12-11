package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.DashboardStats;
import com.eitms.model.TicketDetail;
import com.eitms.model.TicketFilter;
import com.eitms.model.TicketHistoryEntry;
import com.eitms.model.TicketPage;
import com.eitms.model.TicketReference;
import com.eitms.model.TicketSubmission;
import com.eitms.model.TicketSummary;
import com.eitms.security.SessionUser;
import com.eitms.security.TicketVisibility;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TicketDao {
    private static final int PAGE_SIZE = 10;
    private final DatabaseConnectionProvider connections;

    public TicketDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public TicketPage<TicketSummary> findPage(TicketVisibility visibility, TicketFilter filter, int page)
            throws SQLException {
        Predicate predicate = visiblePredicate(visibility);
        appendFilter(predicate, filter);
        long total = count(predicate);
        int totalPages = Math.max(1, (int) Math.ceil((double) total / PAGE_SIZE));
        int currentPage = Math.max(1, Math.min(page, totalPages));
        int offset = (currentPage - 1) * PAGE_SIZE;

        String sql = """
                SELECT t.ticket_id, t.ticket_number, t.current_status, t.priority_code,
                       t.classification_code, rt.type_name, rev.subject,
                       requesting.department_name AS requesting_department,
                       receiving.department_name AS receiving_department, t.updated_at,
                       COALESCE(doc.physical_document_required, FALSE) AS physical_document_required,
                       COALESCE(doc.gate_status, 'NOT_REQUIRED') AS physical_gate_status
                FROM tickets t
                JOIN ticket_request_types rt ON rt.request_type_id = t.request_type_id
                JOIN departments requesting ON requesting.department_id = t.requesting_department_id
                JOIN departments receiving ON receiving.department_id = t.receiving_department_id
                LEFT JOIN ticket_revisions rev
                  ON rev.ticket_id = t.ticket_id
                 AND rev.revision_number = (
                     SELECT MAX(latest.revision_number)
                     FROM ticket_revisions latest
                     WHERE latest.ticket_id = t.ticket_id
                 )
                LEFT JOIN ticket_document_requirements doc ON doc.ticket_id = t.ticket_id
                WHERE %s
                ORDER BY t.updated_at DESC, t.ticket_id DESC
                LIMIT ? OFFSET ?
                """.formatted(predicate.sql());
        List<TicketSummary> tickets = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int parameterIndex = bind(statement, predicate.parameters(), 1);
            statement.setInt(parameterIndex++, PAGE_SIZE);
            statement.setInt(parameterIndex, offset);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    tickets.add(summary(result, null));
                }
            }
        }
        return new TicketPage<>(tickets, currentPage, totalPages, total);
    }

    public DashboardStats dashboardStats(TicketVisibility visibility) throws SQLException {
        Predicate predicate = visiblePredicate(visibility);
        String sql = """
                SELECT COUNT(*) AS total,
                       COALESCE(SUM(t.current_status = 'PENDING_HOD_APPROVAL'), 0) AS pending_count,
                       COALESCE(SUM(t.current_status = 'IN_PROGRESS'), 0) AS progress_count,
                       COALESCE(SUM(t.current_status NOT IN ('CLOSED','REJECTED')
                           AND deadline.effective_deadline_at < UTC_TIMESTAMP(6)), 0) AS overdue_count
                FROM tickets t
                LEFT JOIN ticket_sla_deadlines deadline ON deadline.ticket_id = t.ticket_id
                WHERE %s
                """.formatted(predicate.sql());
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, predicate.parameters(), 1);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return new DashboardStats(
                        result.getLong("total"),
                        result.getLong("pending_count"),
                        result.getLong("progress_count"),
                        result.getLong("overdue_count"));
            }
        }
    }

    public List<TicketSummary> findPendingApprovals(Set<Long> departmentIds) throws SQLException {
        if (departmentIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT t.ticket_id, t.ticket_number, t.current_status, t.priority_code,
                       t.classification_code, rt.type_name, rev.subject,
                       requesting.department_name AS requesting_department,
                       receiving.department_name AS receiving_department, t.updated_at,
                       COALESCE(doc.physical_document_required, FALSE) AS physical_document_required,
                       COALESCE(doc.gate_status, 'NOT_REQUIRED') AS physical_gate_status,
                       stage.stage_code
                FROM ticket_approval_stages stage
                JOIN tickets t ON t.ticket_id = stage.ticket_id
                JOIN ticket_request_types rt ON rt.request_type_id = t.request_type_id
                JOIN departments requesting ON requesting.department_id = t.requesting_department_id
                JOIN departments receiving ON receiving.department_id = t.receiving_department_id
                JOIN ticket_revisions rev
                  ON rev.ticket_id = t.ticket_id
                 AND rev.revision_number = (
                     SELECT MAX(latest.revision_number)
                     FROM ticket_revisions latest
                     WHERE latest.ticket_id = t.ticket_id
                 )
                LEFT JOIN ticket_document_requirements doc ON doc.ticket_id = t.ticket_id
                WHERE stage.department_id IN (%s)
                  AND stage.stage_status = 'PENDING'
                  AND t.current_status = 'PENDING_HOD_APPROVAL'
                ORDER BY t.priority_code, t.created_at
                LIMIT 25
                """.formatted(placeholders(departmentIds.size()));
        List<TicketSummary> tickets = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, new ArrayList<>(departmentIds), 1);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    tickets.add(summary(result, result.getString("stage_code")));
                }
            }
        }
        return List.copyOf(tickets);
    }

    public List<TicketSummary> findAssigned(long userId, Set<Long> departmentIds) throws SQLException {
        if (departmentIds.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT t.ticket_id, t.ticket_number, t.current_status, t.priority_code,
                       t.classification_code, rt.type_name, rev.subject,
                       requesting.department_name AS requesting_department,
                       receiving.department_name AS receiving_department, t.updated_at,
                       COALESCE(doc.physical_document_required, FALSE) AS physical_document_required,
                       COALESCE(doc.gate_status, 'NOT_REQUIRED') AS physical_gate_status
                FROM ticket_assignments assignment
                JOIN user_role_assignments assignee_role
                  ON assignee_role.role_assignment_id = assignment.assignee_role_assignment_id
                 AND assignee_role.user_id = assignment.assignee_user_id
                 AND assignee_role.role_code = 'TECHNICIAN'
                 AND assignee_role.revoked_at IS NULL
                 AND assignee_role.assigned_at <= UTC_TIMESTAMP(6)
                 AND (assignee_role.valid_until IS NULL
                      OR assignee_role.valid_until > UTC_TIMESTAMP(6))
                JOIN tickets t ON t.ticket_id = assignment.ticket_id
                JOIN ticket_request_types rt ON rt.request_type_id = t.request_type_id
                JOIN departments requesting ON requesting.department_id = t.requesting_department_id
                JOIN departments receiving ON receiving.department_id = t.receiving_department_id
                JOIN ticket_revisions rev
                  ON rev.ticket_id = t.ticket_id
                 AND rev.revision_number = (
                     SELECT MAX(latest.revision_number)
                     FROM ticket_revisions latest
                     WHERE latest.ticket_id = t.ticket_id
                 )
                LEFT JOIN ticket_document_requirements doc ON doc.ticket_id = t.ticket_id
                WHERE assignment.assignee_user_id = ?
                  AND assignment.ended_at IS NULL
                  AND assignment.department_id IN (%s)
                  AND t.current_status NOT IN ('CLOSED','REJECTED')
                ORDER BY t.priority_code, t.updated_at DESC
                LIMIT 10
                """.formatted(placeholders(departmentIds.size()));
        List<TicketSummary> tickets = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            bind(statement, new ArrayList<>(departmentIds), 2);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    tickets.add(summary(result, null));
                }
            }
        }
        return List.copyOf(tickets);
    }

    public List<TicketSummary> findPendingVerifications(long requesterUserId) throws SQLException {
        String sql = """
                SELECT t.ticket_id, t.ticket_number, t.current_status, t.priority_code,
                       t.classification_code, rt.type_name, rev.subject,
                       requesting.department_name AS requesting_department,
                       receiving.department_name AS receiving_department, t.updated_at,
                       COALESCE(doc.physical_document_required, FALSE) AS physical_document_required,
                       COALESCE(doc.gate_status, 'NOT_REQUIRED') AS physical_gate_status
                FROM tickets t
                JOIN ticket_request_types rt ON rt.request_type_id = t.request_type_id
                JOIN departments requesting ON requesting.department_id = t.requesting_department_id
                JOIN departments receiving ON receiving.department_id = t.receiving_department_id
                JOIN ticket_revisions rev
                  ON rev.ticket_id = t.ticket_id
                 AND rev.revision_number = (
                     SELECT MAX(latest.revision_number)
                     FROM ticket_revisions latest
                     WHERE latest.ticket_id = t.ticket_id
                 )
                LEFT JOIN ticket_document_requirements doc ON doc.ticket_id = t.ticket_id
                WHERE t.requester_user_id = ?
                  AND t.current_status = 'PENDING_VERIFICATION'
                ORDER BY t.updated_at DESC, t.ticket_id DESC
                LIMIT 25
                """;
        List<TicketSummary> tickets = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requesterUserId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    tickets.add(summary(result, null));
                }
            }
        }
        return List.copyOf(tickets);
    }

    public TicketDetail findVisibleTicket(long ticketId, TicketVisibility visibility) throws SQLException {
        Predicate predicate = visiblePredicate(visibility);
        String sql = """
                SELECT t.ticket_id, t.ticket_number, t.current_status, t.priority_code,
                       t.classification_code, rt.type_name, rev.subject,
                       requesting.department_name AS requesting_department,
                       receiving.department_name AS receiving_department, t.updated_at,
                       COALESCE(doc.physical_document_required, FALSE) AS physical_document_required,
                       COALESCE(doc.gate_status, 'NOT_REQUIRED') AS physical_gate_status,
                       requester.full_name AS requester_name, requester.email AS requester_email,
                       rev.description, rev.justification, rev.impact_summary
                FROM tickets t
                JOIN users requester ON requester.user_id = t.requester_user_id
                JOIN ticket_request_types rt ON rt.request_type_id = t.request_type_id
                JOIN departments requesting ON requesting.department_id = t.requesting_department_id
                JOIN departments receiving ON receiving.department_id = t.receiving_department_id
                JOIN ticket_revisions rev
                  ON rev.ticket_id = t.ticket_id
                 AND rev.revision_number = (
                     SELECT MAX(latest.revision_number)
                     FROM ticket_revisions latest
                     WHERE latest.ticket_id = t.ticket_id
                 )
                LEFT JOIN ticket_document_requirements doc ON doc.ticket_id = t.ticket_id
                WHERE t.ticket_id = ? AND %s
                """.formatted(predicate.sql());
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            bind(statement, predicate.parameters(), 2);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                TicketSummary summary = summary(result, null);
                return new TicketDetail(
                        summary,
                        result.getString("requester_name"),
                        result.getString("requester_email"),
                        result.getString("description"),
                        result.getString("justification"),
                        result.getString("impact_summary"));
            }
        }
    }

    public List<TicketHistoryEntry> history(long ticketId) throws SQLException {
        String sql = """
                SELECT history.event_code, history.previous_status, history.new_status,
                       COALESCE(actor.full_name, 'System') AS actor_name,
                       history.reason, history.happened_at
                FROM ticket_status_history history
                LEFT JOIN users actor ON actor.user_id = history.actor_user_id
                WHERE history.ticket_id = ?
                ORDER BY history.happened_at, history.ticket_history_id
                """;
        List<TicketHistoryEntry> entries = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    entries.add(new TicketHistoryEntry(
                            result.getString("event_code"),
                            result.getString("previous_status"),
                            result.getString("new_status"),
                            result.getString("actor_name"),
                            result.getString("reason"),
                            result.getTimestamp("happened_at")));
                }
            }
        }
        return List.copyOf(entries);
    }

    public void assertSubmitterEligible(Connection connection, long userId, long departmentId)
            throws SQLException {
        String sql = """
                SELECT u.user_id
                FROM users u
                JOIN departments home_department
                  ON home_department.department_id = u.home_department_id
                 AND home_department.is_active = TRUE
                JOIN user_role_assignments assignment ON assignment.user_id = u.user_id
                WHERE u.user_id = ? AND u.account_status = 'ACTIVE'
                  AND u.home_department_id = ?
                  AND assignment.role_code = 'EMPLOYEE'
                  AND assignment.revoked_at IS NULL
                  AND assignment.assigned_at <= UTC_TIMESTAMP(6)
                  AND (assignment.valid_until IS NULL OR assignment.valid_until > UTC_TIMESTAMP(6))
                  AND ((assignment.scope_type = 'ORGANIZATION' AND assignment.department_id IS NULL)
                       OR (assignment.scope_type = 'DEPARTMENT' AND assignment.department_id = ?))
                LIMIT 1
                FOR UPDATE
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, departmentId);
            statement.setLong(3, departmentId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("The active account is not authorized to submit for its department.");
                }
            }
        }
    }

    public void validateSubmissionReferences(Connection connection, TicketSubmission submission,
                                             long requestingDepartmentId) throws SQLException {
        requireActiveId(connection, "ticket_request_types", "request_type_id", submission.requestTypeId(),
                "is_active = TRUE");
        requireActiveId(connection, "ticket_categories", "category_id", submission.categoryId(),
                "is_active = TRUE");
        requireActiveId(connection, "departments", "department_id",
                submission.receivingDepartmentId(), "is_active = TRUE");
        requireCode(connection, "ticket_classifications", "classification_code",
                submission.classificationCode());
        requireCode(connection, "ticket_priorities", "priority_code", submission.priorityCode());

        for (Long ownerDepartmentId : submission.informationOwnerDepartmentIds()) {
            if (ownerDepartmentId == null || ownerDepartmentId <= 0
                    || ownerDepartmentId == requestingDepartmentId
                    || ownerDepartmentId == submission.receivingDepartmentId()) {
                throw new SQLException("Information-owning departments must be active and distinct from the requester and receiver.");
            }
            requireActiveId(connection, "departments", "department_id", ownerDepartmentId, "is_active = TRUE");
        }
    }

    public long insertTicket(Connection connection, SessionUser user, TicketSubmission submission,
                             long requestingDepartmentId, Instant submittedAt) throws SQLException {
        String temporaryReference = "TMP-" + java.util.UUID.randomUUID().toString().replace("-", "");
        String sql = """
                INSERT INTO tickets
                    (ticket_number, requesting_department_id, receiving_department_id,
                     requester_user_id, request_type_id, category_id, classification_code,
                     priority_code, current_status, created_at, first_submitted_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING_HOD_APPROVAL', ?, ?, ?)
                """;
        Timestamp submitted = Timestamp.from(submittedAt);
        long ticketId;
        try (PreparedStatement statement = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, temporaryReference);
            statement.setLong(2, requestingDepartmentId);
            statement.setLong(3, submission.receivingDepartmentId());
            statement.setLong(4, user.getUserId());
            statement.setLong(5, submission.requestTypeId());
            statement.setLong(6, submission.categoryId());
            statement.setString(7, submission.classificationCode());
            statement.setString(8, submission.priorityCode());
            statement.setTimestamp(9, submitted);
            statement.setTimestamp(10, submitted);
            statement.setTimestamp(11, submitted);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database did not return a ticket ID.");
                }
                ticketId = keys.getLong(1);
            }
        }

        String reference = TicketReference.fromId(
                submittedAt.atZone(ZoneOffset.UTC).getYear(), ticketId);
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE tickets SET ticket_number = ? WHERE ticket_id = ?")) {
            statement.setString(1, reference);
            statement.setLong(2, ticketId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("The ticket reference could not be finalized.");
            }
        }
        return ticketId;
    }

    public long insertRevision(Connection connection, long ticketId, SessionUser user,
                               TicketSubmission submission, Instant submittedAt) throws SQLException {
        String sql = """
                INSERT INTO ticket_revisions
                    (ticket_id, revision_number, revision_kind, subject, description,
                     justification, impact_summary, created_by_user_id, created_at, submitted_at)
                VALUES (?, 1, 'INITIAL', ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(
                sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, ticketId);
            statement.setString(2, submission.subject().trim());
            statement.setString(3, submission.description().trim());
            setNullableText(statement, 4, submission.justification());
            setNullableText(statement, 5, submission.impactSummary());
            statement.setLong(6, user.getUserId());
            statement.setTimestamp(7, Timestamp.from(submittedAt));
            statement.setTimestamp(8, Timestamp.from(submittedAt));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database did not return a ticket revision ID.");
                }
                return keys.getLong(1);
            }
        }
    }

    public Map<Long, Long> insertOwners(Connection connection, long ticketId,
                                        SessionUser user, Set<Long> ownerDepartmentIds,
                                        Instant submittedAt) throws SQLException {
        Map<Long, Long> ownerParticipants = new LinkedHashMap<>();
        String sql = """
                INSERT INTO ticket_department_owners
                    (ticket_id, department_id, approval_required, added_by_user_id, added_at)
                VALUES (?, ?, TRUE, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(
                sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            for (Long departmentId : ownerDepartmentIds.stream().sorted().toList()) {
                statement.setLong(1, ticketId);
                statement.setLong(2, departmentId);
                statement.setLong(3, user.getUserId());
                statement.setTimestamp(4, Timestamp.from(submittedAt));
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return an information-owner ID.");
                    }
                    ownerParticipants.put(departmentId, keys.getLong(1));
                }
            }
        }
        return Map.copyOf(ownerParticipants);
    }

    public ApprovalPolicy loadActiveApprovalPolicy(Connection connection) throws SQLException {
        String sql = """
                SELECT approval_policy_version_id
                FROM approval_policy_versions
                WHERE (effective_from IS NULL OR effective_from <= UTC_TIMESTAMP(6))
                  AND (effective_until IS NULL OR effective_until > UTC_TIMESTAMP(6))
                ORDER BY effective_from DESC, created_at DESC, approval_policy_version_id DESC
                LIMIT 2
                """;
        long policyId;
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
                throw new SQLException("No active approval policy is configured.");
            }
            policyId = result.getLong("approval_policy_version_id");
            if (result.next()) {
                throw new SQLException("More than one approval policy is active; configure a single current version.");
            }
        }

        String stageSql = """
                SELECT approval_policy_stage_id, stage_code, stage_order, approver_scope, is_required
                FROM approval_policy_stages
                WHERE approval_policy_version_id = ?
                ORDER BY stage_order
                """;
        List<PolicyStage> stages = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(stageSql)) {
            statement.setLong(1, policyId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    stages.add(new PolicyStage(
                            result.getLong("approval_policy_stage_id"),
                            result.getString("stage_code"),
                            result.getInt("stage_order"),
                            result.getString("approver_scope"),
                            result.getBoolean("is_required")));
                }
            }
        }
        if (stages.stream().noneMatch(stage ->
                "REQUESTING_HOD".equals(stage.approverScope()) && stage.required())) {
            throw new SQLException("The active approval policy has no required requesting-HoD stage.");
        }
        return new ApprovalPolicy(policyId, List.copyOf(stages));
    }

    public long insertApprovalCycle(Connection connection, long ticketId, long revisionId,
                                    ApprovalPolicy policy, Instant submittedAt) throws SQLException {
        String sql = """
                INSERT INTO approval_cycles
                    (ticket_id, ticket_revision_id, cycle_number, approval_policy_version_id,
                     cycle_status, opened_at)
                VALUES (?, ?, 1, ?, 'OPEN', ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(
                sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, revisionId);
            statement.setLong(3, policy.policyVersionId());
            statement.setTimestamp(4, Timestamp.from(submittedAt));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database did not return an approval cycle ID.");
                }
                return keys.getLong(1);
            }
        }
    }

    public void insertApprovalStage(Connection connection, long cycleId, long ticketId,
                                    long policyStageId, Long ownerParticipantId, long departmentId,
                                    String stageCode, int order, String stageType) throws SQLException {
        String sql = """
                INSERT INTO ticket_approval_stages
                    (approval_cycle_id, ticket_id, approval_policy_stage_id,
                     owner_participant_id, department_id, stage_code, stage_order,
                     stage_type, stage_status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING')
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, cycleId);
            statement.setLong(2, ticketId);
            statement.setLong(3, policyStageId);
            if (ownerParticipantId == null) {
                statement.setNull(4, Types.BIGINT);
            } else {
                statement.setLong(4, ownerParticipantId);
            }
            statement.setLong(5, departmentId);
            statement.setString(6, stageCode);
            statement.setInt(7, order);
            statement.setString(8, stageType);
            statement.executeUpdate();
        }
    }

    public SlaTarget loadActiveSlaTarget(Connection connection, long requestTypeId,
                                         String priorityCode) throws SQLException {
        String sql = """
                SELECT policy.sla_policy_version_id, target.sla_target_id, target.target_seconds,
                       policy.clock_start_event, policy.is_demonstration
                FROM sla_policy_versions policy
                JOIN sla_policy_targets target
                  ON target.sla_policy_version_id = policy.sla_policy_version_id
                WHERE target.request_type_id = ? AND target.priority_code = ?
                  AND (policy.effective_from IS NULL OR policy.effective_from <= UTC_TIMESTAMP(6))
                  AND (policy.effective_until IS NULL OR policy.effective_until > UTC_TIMESTAMP(6))
                  AND policy.clock_start_event IS NOT NULL
                ORDER BY policy.effective_from DESC, policy.created_at DESC,
                         policy.sla_policy_version_id DESC
                LIMIT 2
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestTypeId);
            statement.setString(2, priorityCode);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("No active SLA target is configured for this request type and priority.");
                }
                SlaTarget target = new SlaTarget(
                        result.getLong("sla_policy_version_id"),
                        result.getLong("sla_target_id"),
                        result.getInt("target_seconds"),
                        result.getString("clock_start_event"),
                        result.getBoolean("is_demonstration"));
                if (result.next()) {
                    throw new SQLException("More than one SLA target is active for this request type and priority.");
                }
                if (!"TICKET_SUBMITTED".equals(target.clockStartEvent())) {
                    throw new SQLException("The active SLA clock must start at TICKET_SUBMITTED for this milestone.");
                }
                return target;
            }
        }
    }

    public void insertSlaSnapshotAndDeadline(Connection connection, long ticketId, SessionUser user,
                                             TicketSubmission submission, SlaTarget target,
                                             Instant submittedAt) throws SQLException {
        String snapshotSql = """
                INSERT INTO ticket_sla_snapshots
                    (ticket_id, sla_policy_version_id, sla_target_id, request_type_id,
                     priority_code, target_seconds, clock_start_event_snapshot,
                     captured_at, captured_by_user_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(snapshotSql)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, target.policyVersionId());
            statement.setLong(3, target.targetId());
            statement.setLong(4, submission.requestTypeId());
            statement.setString(5, submission.priorityCode());
            statement.setInt(6, target.targetSeconds());
            statement.setString(7, target.clockStartEvent());
            statement.setTimestamp(8, Timestamp.from(submittedAt));
            statement.setLong(9, user.getUserId());
            statement.executeUpdate();
        }

        Instant baseDeadline = submittedAt.plusSeconds(target.targetSeconds());
        String deadlineSql = """
                INSERT INTO ticket_sla_deadlines
                    (ticket_id, original_base_deadline_at, effective_deadline_at,
                     cumulative_adjustment_seconds, recalculated_at)
                VALUES (?, ?, ?, 0, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(deadlineSql)) {
            statement.setLong(1, ticketId);
            statement.setTimestamp(2, Timestamp.from(baseDeadline));
            statement.setTimestamp(3, Timestamp.from(baseDeadline));
            statement.setTimestamp(4, Timestamp.from(submittedAt));
            statement.executeUpdate();
        }
    }

    public DocumentRule loadDocumentRule(Connection connection, long requestTypeId,
                                         String classificationCode) throws SQLException {
        String sql = """
                SELECT version.document_policy_version_id, rule.document_policy_rule_id,
                       rule.physical_document_required, rule.required_hod_signatures
                FROM physical_document_policy_versions version
                JOIN physical_document_policy_rules rule
                  ON rule.document_policy_version_id = version.document_policy_version_id
                WHERE rule.request_type_id = ? AND rule.classification_code = ?
                  AND (version.effective_from IS NULL OR version.effective_from <= UTC_TIMESTAMP(6))
                  AND (version.effective_until IS NULL OR version.effective_until > UTC_TIMESTAMP(6))
                ORDER BY version.effective_from DESC, version.created_at DESC,
                         version.document_policy_version_id DESC
                LIMIT 2
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestTypeId);
            statement.setString(2, classificationCode);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("No physical-document rule is configured for this request.");
                }
                DocumentRule rule = new DocumentRule(
                        result.getLong("document_policy_version_id"),
                        result.getLong("document_policy_rule_id"),
                        result.getBoolean("physical_document_required"),
                        result.getInt("required_hod_signatures"));
                if (result.next()) {
                    throw new SQLException("More than one physical-document rule is active for this request.");
                }
                return rule;
            }
        }
    }

    public void insertDocumentRequirement(Connection connection, long ticketId, DocumentRule rule,
                                          Instant submittedAt) throws SQLException {
        String sql = """
                INSERT INTO ticket_document_requirements
                    (ticket_id, document_policy_rule_id, physical_document_required,
                     required_hod_signatures, gate_status, policy_snapshot_json, determined_at)
                VALUES (?, ?, ?, ?, ?, JSON_OBJECT(
                    'policyVersionId', ?, 'ruleId', ?, 'physicalDocumentRequired', ?,
                    'requiredHodSignatures', ?), ?)
                """;
        String gateStatus = rule.required() ? "PENDING" : "NOT_REQUIRED";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, rule.ruleId());
            statement.setBoolean(3, rule.required());
            statement.setInt(4, rule.requiredSignatures());
            statement.setString(5, gateStatus);
            statement.setLong(6, rule.policyVersionId());
            statement.setLong(7, rule.ruleId());
            statement.setBoolean(8, rule.required());
            statement.setInt(9, rule.requiredSignatures());
            statement.setTimestamp(10, Timestamp.from(submittedAt));
            statement.executeUpdate();
        }
    }

    public long activeDepartmentHead(Connection connection, long departmentId) throws SQLException {
        String sql = """
                SELECT assignment.user_id
                FROM user_role_assignments assignment
                JOIN users u ON u.user_id = assignment.user_id
                WHERE assignment.role_code = 'HOD'
                  AND assignment.scope_type = 'DEPARTMENT'
                  AND assignment.department_id = ?
                  AND assignment.revoked_at IS NULL
                  AND assignment.assigned_at <= UTC_TIMESTAMP(6)
                  AND (assignment.valid_until IS NULL OR assignment.valid_until > UTC_TIMESTAMP(6))
                  AND u.account_status = 'ACTIVE'
                LIMIT 2
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, departmentId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("No active HoD is configured for department " + departmentId + ".");
                }
                long userId = result.getLong(1);
                if (result.next()) {
                    throw new SQLException("More than one active HoD is configured for department " + departmentId + ".");
                }
                return userId;
            }
        }
    }

    public void insertNotification(Connection connection, long recipientId, long ticketId,
                                  String type, String title, String message,
                                  Instant happenedAt) throws SQLException {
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

    public void insertHistory(Connection connection, long ticketId, long actorId, String event,
                              String previousStatus, String newStatus, Instant happenedAt)
            throws SQLException {
        String sql = """
                INSERT INTO ticket_status_history
                    (ticket_id, actor_user_id, event_code, previous_status, new_status, happened_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, actorId);
            statement.setString(3, event);
            setNullableText(statement, 4, previousStatus);
            setNullableText(statement, 5, newStatus);
            statement.setTimestamp(6, Timestamp.from(happenedAt));
            statement.executeUpdate();
        }
    }

    private long count(Predicate predicate) throws SQLException {
        String sql = "SELECT COUNT(*) FROM tickets t WHERE " + predicate.sql();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, predicate.parameters(), 1);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getLong(1);
            }
        }
    }

    private static Predicate visiblePredicate(TicketVisibility visibility) {
        if (visibility.organizationAdmin()) {
            return new Predicate("1 = 1", new ArrayList<>());
        }
        List<String> alternatives = new ArrayList<>();
        List<Object> parameters = new ArrayList<>();
        List<Long> hodDepartments = visibility.hodDepartments().stream().sorted().toList();
        List<Long> technicianDepartments = visibility.technicianDepartments().stream().sorted().toList();
        alternatives.add("t.requester_user_id = ?");
        parameters.add(visibility.userId());

        if (!hodDepartments.isEmpty()) {
            String departments = placeholders(hodDepartments.size());
            alternatives.add("(t.requesting_department_id IN (" + departments + ") "
                    + "OR EXISTS (SELECT 1 FROM ticket_approval_stages scoped_stage "
                    + "WHERE scoped_stage.ticket_id = t.ticket_id "
                    + "AND scoped_stage.department_id IN (" + departments + ")) "
                    + "OR (t.receiving_department_id IN (" + departments + ") "
                    + "AND t.current_status IN ('APPROVED','ASSIGNED','IN_PROGRESS','ON_HOLD',"
                    + "'RESOLVED','PENDING_VERIFICATION','CLOSED','REOPENED')))");
            parameters.addAll(hodDepartments);
            parameters.addAll(hodDepartments);
            parameters.addAll(hodDepartments);
        }
        if (!technicianDepartments.isEmpty()) {
            alternatives.add("EXISTS (SELECT 1 FROM ticket_assignments scoped_assignment "
                    + "WHERE scoped_assignment.ticket_id = t.ticket_id "
                    + "AND scoped_assignment.assignee_user_id = ? "
                    + "AND scoped_assignment.department_id IN ("
                    + placeholders(technicianDepartments.size()) + "))");
            parameters.add(visibility.userId());
            parameters.addAll(technicianDepartments);
        }
        return new Predicate("(" + String.join(" OR ", alternatives) + ")", parameters);
    }

    private static void appendFilter(Predicate predicate, TicketFilter filter) {
        if (!filter.status().isEmpty()) {
            predicate.add("t.current_status = ?", filter.status());
        }
        if (!filter.priority().isEmpty()) {
            predicate.add("t.priority_code = ?", filter.priority());
        }
        if (!filter.search().isEmpty()) {
            String searchPattern = "%" + filter.search() + "%";
            predicate.add("(t.ticket_number LIKE ? OR EXISTS ("
                    + "SELECT 1 FROM ticket_revisions search_revision "
                    + "WHERE search_revision.ticket_id = t.ticket_id "
                    + "AND search_revision.revision_number = ("
                    + "SELECT MAX(latest_revision.revision_number) "
                    + "FROM ticket_revisions latest_revision "
                    + "WHERE latest_revision.ticket_id = t.ticket_id) "
                    + "AND search_revision.subject LIKE ?))",
                    searchPattern, searchPattern);
        }
    }

    private static TicketSummary summary(ResultSet result, String approvalStage) throws SQLException {
        return new TicketSummary(
                result.getLong("ticket_id"),
                result.getString("ticket_number"),
                result.getString("subject"),
                result.getString("current_status"),
                result.getString("priority_code"),
                result.getString("classification_code"),
                result.getString("type_name"),
                result.getString("requesting_department"),
                result.getString("receiving_department"),
                result.getTimestamp("updated_at"),
                approvalStage,
                result.getBoolean("physical_document_required"),
                result.getString("physical_gate_status"));
    }

    private static void requireActiveId(Connection connection, String table, String column,
                                        long id, String activeClause) throws SQLException {
        String sql = "SELECT 1 FROM " + table + " WHERE " + column + " = ? AND " + activeClause;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("A selected request reference is unavailable.");
                }
            }
        }
    }

    private static void requireCode(Connection connection, String table, String column, String code)
            throws SQLException {
        String sql = "SELECT 1 FROM " + table + " WHERE " + column + " = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, code);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("A selected request reference is unavailable.");
                }
            }
        }
    }

    private static void setNullableText(PreparedStatement statement, int index, String value)
            throws SQLException {
        if (value == null || value.isBlank()) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, value.trim());
        }
    }

    private static int bind(PreparedStatement statement, List<?> values, int firstIndex)
            throws SQLException {
        int index = firstIndex;
        for (Object value : values) {
            if (value instanceof Long longValue) {
                statement.setLong(index++, longValue);
            } else if (value instanceof Integer integerValue) {
                statement.setInt(index++, integerValue);
            } else {
                statement.setString(index++, String.valueOf(value));
            }
        }
        return index;
    }

    private static String placeholders(int count) {
        return String.join(",", java.util.Collections.nCopies(count, "?"));
    }

    public record PolicyStage(long stageId, String stageCode, int stageOrder,
                              String approverScope, boolean required) {
    }

    public record ApprovalPolicy(long policyVersionId, List<PolicyStage> stages) {
    }

    public record SlaTarget(long policyVersionId, long targetId, int targetSeconds,
                            String clockStartEvent, boolean demonstration) {
    }

    public record DocumentRule(long policyVersionId, long ruleId, boolean required,
                               int requiredSignatures) {
    }

    private static final class Predicate {
        private final String baseSql;
        private final List<Object> parameters;
        private final List<String> conditions = new ArrayList<>();

        private Predicate(String baseSql, List<Object> parameters) {
            this.baseSql = baseSql;
            this.parameters = parameters;
        }

        private void add(String condition, Object... values) {
            conditions.add(condition);
            parameters.addAll(List.of(values));
        }

        private String sql() {
            return conditions.isEmpty()
                    ? baseSql
                    : baseSql + " AND " + String.join(" AND ", conditions);
        }

        private List<Object> parameters() {
            return parameters;
        }
    }
}
