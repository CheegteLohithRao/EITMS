package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.ApprovalDecisionRecord;
import com.eitms.model.ApprovalQueueFilter;
import com.eitms.model.ApprovalQueueItem;
import com.eitms.model.AttachmentSummary;
import com.eitms.model.EligibleAssignee;
import com.eitms.model.HodDashboardStats;
import com.eitms.model.TicketPage;
import com.eitms.model.TicketSummary;
import com.eitms.model.TicketWorkflowContext;

import java.sql.Connection;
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

public final class HodWorkflowDao {
    private static final int PAGE_SIZE = 10;
    private final DatabaseConnectionProvider connections;

    public HodWorkflowDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public HodDashboardStats hodDashboardStats(Set<Long> hodDepartments) throws SQLException {
        if (hodDepartments.isEmpty()) {
            return new HodDashboardStats(0, 0, 0, 0, 0);
        }
        String deptPlaceholders = placeholders(hodDepartments.size());
        String pendingSql = """
                SELECT COUNT(*)
                FROM ticket_approval_stages stage
                JOIN approval_cycles cycle ON cycle.approval_cycle_id = stage.approval_cycle_id
                JOIN tickets t ON t.ticket_id = stage.ticket_id
                WHERE stage.department_id IN (%s)
                  AND stage.stage_status = 'PENDING'
                  AND cycle.cycle_status = 'OPEN'
                  AND t.current_status = 'PENDING_HOD_APPROVAL'
                """.formatted(deptPlaceholders);
        String deptTicketsSql = """
                SELECT COALESCE(SUM(t.receiving_department_id IN (%s) AND t.current_status = 'APPROVED'), 0) AS approved_unassigned,
                       COALESCE(SUM(t.receiving_department_id IN (%s) AND t.current_status = 'ASSIGNED'), 0) AS assigned_count,
                       COALESCE(SUM((t.requesting_department_id IN (%s)
                           OR EXISTS (SELECT 1 FROM ticket_approval_stages s WHERE s.ticket_id = t.ticket_id AND s.department_id IN (%s)))
                           AND t.current_status = 'REJECTED'), 0) AS rejected_count,
                       COALESCE(SUM((t.requesting_department_id IN (%s)
                           OR (t.receiving_department_id IN (%s)
                               AND t.current_status IN ('APPROVED','ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION','REOPENED')))
                           AND t.priority_code IN ('P1','P2')
                           AND t.current_status NOT IN ('CLOSED','REJECTED')), 0) AS critical_high_count
                FROM tickets t
                """.formatted(deptPlaceholders, deptPlaceholders, deptPlaceholders, deptPlaceholders,
                deptPlaceholders, deptPlaceholders);

        List<Long> sortedDepts = hodDepartments.stream().sorted().toList();
        try (Connection connection = connections.getConnection()) {
            long pending = 0;
            try (PreparedStatement ps = connection.prepareStatement(pendingSql)) {
                bindLongs(ps, sortedDepts, 1);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        pending = rs.getLong(1);
                    }
                }
            }
            try (PreparedStatement ps = connection.prepareStatement(deptTicketsSql)) {
                int idx = 1;
                for (int i = 0; i < 6; i++) {
                    idx = bindLongs(ps, sortedDepts, idx);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return new HodDashboardStats(
                            pending,
                            rs.getLong("approved_unassigned"),
                            rs.getLong("assigned_count"),
                            rs.getLong("rejected_count"),
                            rs.getLong("critical_high_count"));
                }
            }
        }
    }

    public List<TicketSummary> findRecentHodTickets(Set<Long> hodDepartments) throws SQLException {
        if (hodDepartments.isEmpty()) {
            return List.of();
        }
        String deptPlaceholders = placeholders(hodDepartments.size());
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
                WHERE (t.requesting_department_id IN (%s)
                       OR EXISTS (SELECT 1 FROM ticket_approval_stages s WHERE s.ticket_id = t.ticket_id AND s.department_id IN (%s))
                       OR (t.receiving_department_id IN (%s)
                           AND t.current_status IN ('APPROVED','ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION','CLOSED','REOPENED')))
                ORDER BY COALESCE(t.first_submitted_at, t.created_at) DESC, t.ticket_id DESC
                LIMIT 8
                """.formatted(deptPlaceholders, deptPlaceholders, deptPlaceholders);
        List<Long> sortedDepts = hodDepartments.stream().sorted().toList();
        List<TicketSummary> items = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            int idx = bindLongs(ps, sortedDepts, 1);
            idx = bindLongs(ps, sortedDepts, idx);
            bindLongs(ps, sortedDepts, idx);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new TicketSummary(
                            rs.getLong("ticket_id"),
                            rs.getString("ticket_number"),
                            rs.getString("subject"),
                            rs.getString("current_status"),
                            rs.getString("priority_code"),
                            rs.getString("classification_code"),
                            rs.getString("type_name"),
                            rs.getString("requesting_department"),
                            rs.getString("receiving_department"),
                            rs.getTimestamp("updated_at"),
                            null,
                            rs.getBoolean("physical_document_required"),
                            rs.getString("physical_gate_status")));
                }
            }
        }
        return List.copyOf(items);
    }

    public TicketPage<ApprovalQueueItem> findApprovalQueue(Set<Long> hodDepartments,
                                                           ApprovalQueueFilter filter, int page)
            throws SQLException {
        if (hodDepartments.isEmpty()) {
            return new TicketPage<>(List.of(), 1, 1, 0);
        }
        List<Long> sortedDepts = hodDepartments.stream().sorted().toList();
        StringBuilder where = new StringBuilder("stage.department_id IN (" + placeholders(sortedDepts.size()) + ")");
        List<Object> params = new ArrayList<>(sortedDepts);

        if (filter.status().isEmpty()) {
            where.append(" AND stage.stage_status = 'PENDING' AND cycle.cycle_status = 'OPEN' AND t.current_status = 'PENDING_HOD_APPROVAL'");
        } else {
            where.append(" AND stage.stage_status = ?");
            params.add(filter.status());
            if ("PENDING".equals(filter.status())) {
                where.append(" AND cycle.cycle_status = 'OPEN' AND t.current_status = 'PENDING_HOD_APPROVAL'");
            }
        }
        if (!filter.ticketNumber().isEmpty()) {
            where.append(" AND t.ticket_number LIKE ?");
            params.add("%" + filter.ticketNumber() + "%");
        }
        if (!filter.requester().isEmpty()) {
            where.append(" AND requester.full_name LIKE ?");
            params.add("%" + filter.requester() + "%");
        }
        if (!filter.priority().isEmpty()) {
            where.append(" AND t.priority_code = ?");
            params.add(filter.priority());
        }
        if (filter.requestTypeId() > 0) {
            where.append(" AND t.request_type_id = ?");
            params.add(filter.requestTypeId());
        }
        if (!filter.submittedDate().isEmpty()) {
            where.append(" AND DATE(COALESCE(t.first_submitted_at, t.created_at)) = ?");
            params.add(filter.submittedDate());
        }

        String fromClause = """
                FROM ticket_approval_stages stage
                JOIN approval_cycles cycle ON cycle.approval_cycle_id = stage.approval_cycle_id
                JOIN tickets t ON t.ticket_id = stage.ticket_id
                JOIN users requester ON requester.user_id = t.requester_user_id
                JOIN ticket_request_types rt ON rt.request_type_id = t.request_type_id
                JOIN ticket_categories cat ON cat.category_id = t.category_id
                LEFT JOIN ticket_revisions rev ON rev.ticket_revision_id = cycle.ticket_revision_id
                LEFT JOIN ticket_document_requirements doc ON doc.ticket_id = t.ticket_id
                WHERE %s
                """.formatted(where.toString());

        long total;
        try (Connection connection = connections.getConnection();
             PreparedStatement countPs = connection.prepareStatement("SELECT COUNT(*) " + fromClause)) {
            bindObjects(countPs, params, 1);
            try (ResultSet rs = countPs.executeQuery()) {
                rs.next();
                total = rs.getLong(1);
            }
        }

        int totalPages = Math.max(1, (int) Math.ceil((double) total / PAGE_SIZE));
        int currentPage = Math.max(1, Math.min(page, totalPages));
        int offset = (currentPage - 1) * PAGE_SIZE;

        String selectSql = """
                SELECT t.ticket_id, t.ticket_number, rev.subject, requester.full_name AS requester_name,
                       rt.type_name, cat.category_name, t.classification_code, t.priority_code,
                       COALESCE(t.first_submitted_at, t.created_at) AS submitted_at,
                       t.current_status,
                       COALESCE(doc.physical_document_required, FALSE) AS physical_document_required,
                       COALESCE(doc.gate_status, 'NOT_REQUIRED') AS physical_gate_status,
                       stage.ticket_approval_stage_id, stage.stage_code, stage.stage_status,
                       cycle.cycle_number, stage.department_id, cycle.cycle_status
                """ + fromClause + """
                ORDER BY t.priority_code, submitted_at ASC, t.ticket_id DESC
                LIMIT ? OFFSET ?
                """;
        List<ApprovalQueueItem> items = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(selectSql)) {
            int idx = bindObjects(ps, params, 1);
            ps.setInt(idx++, PAGE_SIZE);
            ps.setInt(idx, offset);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new ApprovalQueueItem(
                            rs.getLong("ticket_id"),
                            rs.getString("ticket_number"),
                            rs.getString("subject"),
                            rs.getString("requester_name"),
                            rs.getString("type_name"),
                            rs.getString("category_name"),
                            rs.getString("classification_code"),
                            rs.getString("priority_code"),
                            rs.getTimestamp("submitted_at"),
                            rs.getString("current_status"),
                            rs.getBoolean("physical_document_required"),
                            rs.getString("physical_gate_status"),
                            rs.getLong("ticket_approval_stage_id"),
                            rs.getString("stage_code"),
                            rs.getString("stage_status"),
                            rs.getInt("cycle_number"),
                            rs.getLong("department_id"),
                            rs.getString("cycle_status")));
                }
            }
        }
        return new TicketPage<>(items, currentPage, totalPages, total);
    }

    public BatchItemSnapshot findBatchItemSnapshot(long ticketId, long stageId) throws SQLException {
        String sql = """
                SELECT t.ticket_id, t.ticket_number, t.current_status, t.updated_at, t.priority_code,
                       c.ticket_revision_id, c.cycle_number, c.cycle_status,
                       stage.ticket_approval_stage_id, stage.department_id, stage.stage_status
                FROM tickets t
                JOIN ticket_approval_stages stage
                  ON stage.ticket_id = t.ticket_id
                JOIN approval_cycles c
                  ON c.approval_cycle_id = stage.approval_cycle_id
                 AND c.ticket_id = stage.ticket_id
                WHERE t.ticket_id = ? AND stage.ticket_approval_stage_id = ?
                """;
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            ps.setLong(2, stageId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new BatchItemSnapshot(
                        rs.getLong("ticket_id"),
                        rs.getString("ticket_number"),
                        rs.getString("current_status"),
                        rs.getTimestamp("updated_at"),
                        rs.getString("priority_code"),
                        rs.getLong("ticket_revision_id"),
                        rs.getLong("ticket_approval_stage_id"),
                        rs.getLong("department_id"),
                        rs.getString("stage_status"),
                        rs.getInt("cycle_number"),
                        rs.getString("cycle_status"));
            }
        }
    }

    public long createApprovalBatch(Connection connection, long actorUserId, long departmentId,
                                    String commonRemark, Instant confirmedAt) throws SQLException {
        String sql = """
                INSERT INTO approval_batches
                    (created_by_user_id, department_id, batch_status, created_at,
                     confirmed_by_user_id, confirmed_at, common_remark)
                VALUES (?, ?, 'PROCESSING', ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, actorUserId);
            ps.setLong(2, departmentId);
            ps.setTimestamp(3, Timestamp.from(confirmedAt));
            ps.setLong(4, actorUserId);
            ps.setTimestamp(5, Timestamp.from(confirmedAt));
            if (commonRemark == null || commonRemark.isBlank()) {
                ps.setNull(6, Types.VARCHAR);
            } else {
                ps.setString(6, commonRemark.trim());
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The approval batch ID was not returned.");
                }
                return keys.getLong(1);
            }
        }
    }

    public long insertApprovalBatchItem(Connection connection, long batchId, BatchItemSnapshot snapshot,
                                        String previewResult, String previewReason, String outcome,
                                        Instant selectedAt, Instant processedAt) throws SQLException {
        String sql = """
                INSERT INTO approval_batch_items
                    (approval_batch_id, ticket_id, ticket_approval_stage_id,
                     selected_ticket_revision_id, selected_ticket_status, selected_ticket_updated_at,
                     selected_priority_code, selected_stage_status, selected_at, preview_result,
                     preview_reason, previewed_at, outcome, reason, processed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, batchId);
            ps.setLong(2, snapshot.ticketId());
            ps.setLong(3, snapshot.stageId());
            ps.setLong(4, snapshot.ticketRevisionId());
            ps.setString(5, snapshot.ticketStatus());
            ps.setTimestamp(6, snapshot.ticketUpdatedAt());
            ps.setString(7, snapshot.priorityCode());
            ps.setString(8, snapshot.stageStatus());
            ps.setTimestamp(9, Timestamp.from(selectedAt));
            ps.setString(10, previewResult);
            if (previewReason == null || previewReason.isBlank()) {
                ps.setNull(11, Types.VARCHAR);
            } else {
                ps.setString(11, previewReason);
            }
            ps.setTimestamp(12, Timestamp.from(selectedAt));
            ps.setString(13, outcome);
            if (previewReason == null || previewReason.isBlank()) {
                ps.setNull(14, Types.VARCHAR);
            } else {
                ps.setString(14, previewReason);
            }
            if (processedAt == null) {
                ps.setNull(15, Types.TIMESTAMP);
            } else {
                ps.setTimestamp(15, Timestamp.from(processedAt));
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The approval batch item ID was not returned.");
                }
                return keys.getLong(1);
            }
        }
    }

    public void completeApprovalBatchItem(Connection connection, long batchItemId,
                                          long decisionId, Instant processedAt) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                UPDATE approval_batch_items
                SET outcome = 'SUCCESS', approval_decision_id = ?, processed_at = ?
                WHERE approval_batch_item_id = ? AND outcome = 'PENDING'
                """)) {
            ps.setLong(1, decisionId);
            ps.setTimestamp(2, Timestamp.from(processedAt));
            ps.setLong(3, batchItemId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("The pending approval batch item could not be completed.");
            }
        }
    }

    public void failApprovalBatchItem(Connection connection, long batchItemId, String outcome,
                                      String reason, Instant processedAt) throws SQLException {
        if (!"SKIPPED".equals(outcome) && !"FAILED".equals(outcome)) {
            throw new IllegalArgumentException("Unsupported batch item outcome.");
        }
        try (PreparedStatement ps = connection.prepareStatement("""
                UPDATE approval_batch_items
                SET outcome = ?, reason = ?, processed_at = ?
                WHERE approval_batch_item_id = ? AND outcome = 'PENDING'
                """)) {
            ps.setString(1, outcome);
            ps.setString(2, reason);
            ps.setTimestamp(3, Timestamp.from(processedAt));
            ps.setLong(4, batchItemId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("The pending approval batch item could not be marked as failed.");
            }
        }
    }

    public void finishApprovalBatch(Connection connection, long batchId, String status,
                                    Instant completedAt) throws SQLException {
        if (!Set.of("COMPLETED", "PARTIAL", "FAILED").contains(status)) {
            throw new IllegalArgumentException("Unsupported approval batch status.");
        }
        try (PreparedStatement ps = connection.prepareStatement("""
                UPDATE approval_batches
                SET batch_status = ?, completed_at = ?
                WHERE approval_batch_id = ? AND batch_status = 'PROCESSING'
                """)) {
            ps.setString(1, status);
            ps.setTimestamp(2, Timestamp.from(completedAt));
            ps.setLong(3, batchId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("The approval batch could not be finalized.");
            }
        }
    }

    public void insertBulkAuditEvent(Connection connection, long actorUserId, String decision,
                                     int selected, int succeeded, int failed, String batchIds,
                                     String remarks, Instant happenedAt) throws SQLException {
        String eventCode = "REJECTED".equals(decision)
                ? "BULK_TICKET_APPROVAL_REJECTED" : "BULK_TICKET_APPROVAL_APPROVED";
        String sql = """
                INSERT INTO system_audit_events
                    (actor_user_id, event_code, entity_type, entity_id, previous_value,
                     new_value, remarks, happened_at)
                VALUES (?, ?, 'APPROVAL_BATCH', NULL,
                        JSON_OBJECT('action', ?, 'selected', ?),
                        JSON_OBJECT('succeeded', ?, 'failed', ?, 'batchIds', ?), ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, actorUserId);
            ps.setString(2, eventCode);
            ps.setString(3, decision);
            ps.setInt(4, selected);
            ps.setInt(5, succeeded);
            ps.setInt(6, failed);
            ps.setString(7, batchIds);
            ps.setString(8, remarks);
            ps.setTimestamp(9, Timestamp.from(happenedAt));
            ps.executeUpdate();
        }
    }

    public TicketWorkflowContext findWorkflowContext(long ticketId, Set<Long> hodDepartments) throws SQLException {
        String sql = """
                SELECT t.receiving_department_id, cat.category_name,
                       COALESCE(rev.revision_number, 1) AS revision_number,
                       COALESCE(t.first_submitted_at, t.created_at) AS submitted_at,
                       sla.target_seconds, dl.original_base_deadline_at, dl.effective_deadline_at,
                       COALESCE(doc.required_hod_signatures, 0) AS required_hod_signatures,
                       (SELECT COUNT(*) FROM ticket_physical_signatures sig WHERE sig.ticket_id = t.ticket_id) AS recorded_signatures,
                       cycle.cycle_number, cycle.cycle_status,
                       assignee.full_name AS assignee_name,
                       assigner.full_name AS assigned_by_name,
                       ta.assigned_at, ta.assignment_reason
                FROM tickets t
                JOIN ticket_categories cat ON cat.category_id = t.category_id
                LEFT JOIN ticket_revisions rev
                  ON rev.ticket_id = t.ticket_id
                 AND rev.revision_number = (SELECT MAX(r2.revision_number) FROM ticket_revisions r2 WHERE r2.ticket_id = t.ticket_id)
                LEFT JOIN ticket_sla_snapshots sla ON sla.ticket_id = t.ticket_id
                LEFT JOIN ticket_sla_deadlines dl ON dl.ticket_id = t.ticket_id
                LEFT JOIN ticket_document_requirements doc ON doc.ticket_id = t.ticket_id
                LEFT JOIN approval_cycles cycle
                  ON cycle.ticket_id = t.ticket_id
                 AND cycle.cycle_number = (SELECT MAX(c2.cycle_number) FROM approval_cycles c2 WHERE c2.ticket_id = t.ticket_id)
                LEFT JOIN ticket_assignments ta ON ta.ticket_id = t.ticket_id AND ta.ended_at IS NULL
                LEFT JOIN users assignee ON assignee.user_id = ta.assignee_user_id
                LEFT JOIN users assigner ON assigner.user_id = ta.assigned_by_user_id
                WHERE t.ticket_id = ?
                """;
        try (Connection connection = connections.getConnection()) {
            long receivingDeptId;
            String categoryName;
            int revNum;
            Timestamp submittedAt;
            Integer slaTargetSeconds;
            Timestamp slaBase;
            Timestamp slaEffective;
            int reqSigs;
            int recSigs;
            Integer cycleNum;
            String cycleStatus;
            String assigneeName;
            String assignedByName;
            Timestamp assignedAt;
            String assignmentReason;

            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, ticketId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return null;
                    }
                    receivingDeptId = rs.getLong("receiving_department_id");
                    categoryName = rs.getString("category_name");
                    revNum = rs.getInt("revision_number");
                    submittedAt = rs.getTimestamp("submitted_at");
                    int targetVal = rs.getInt("target_seconds");
                    slaTargetSeconds = rs.wasNull() ? null : targetVal;
                    slaBase = rs.getTimestamp("original_base_deadline_at");
                    slaEffective = rs.getTimestamp("effective_deadline_at");
                    reqSigs = rs.getInt("required_hod_signatures");
                    recSigs = rs.getInt("recorded_signatures");
                    int cycleVal = rs.getInt("cycle_number");
                    cycleNum = rs.wasNull() ? null : cycleVal;
                    cycleStatus = rs.getString("cycle_status");
                    assigneeName = rs.getString("assignee_name");
                    assignedByName = rs.getString("assigned_by_name");
                    assignedAt = rs.getTimestamp("assigned_at");
                    assignmentReason = rs.getString("assignment_reason");
                }
            }

            Long pendingStageId = null;
            String pendingStageCode = null;
            String pendingStageType = null;
            String pendingStageDeptName = null;
            if (!hodDepartments.isEmpty()) {
                List<Long> sortedDepts = hodDepartments.stream().sorted().toList();
                String stageSql = """
                        SELECT stage.ticket_approval_stage_id, stage.stage_code, stage.stage_type, d.department_name
                        FROM ticket_approval_stages stage
                        JOIN approval_cycles cycle ON cycle.approval_cycle_id = stage.approval_cycle_id
                        JOIN tickets t ON t.ticket_id = stage.ticket_id
                        JOIN departments d ON d.department_id = stage.department_id
                        WHERE stage.ticket_id = ?
                          AND stage.department_id IN (%s)
                          AND stage.stage_status = 'PENDING'
                          AND cycle.cycle_status = 'OPEN'
                          AND t.current_status = 'PENDING_HOD_APPROVAL'
                        ORDER BY stage.stage_order ASC
                        LIMIT 1
                        """.formatted(placeholders(sortedDepts.size()));
                try (PreparedStatement ps = connection.prepareStatement(stageSql)) {
                    ps.setLong(1, ticketId);
                    bindLongs(ps, sortedDepts, 2);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            pendingStageId = rs.getLong("ticket_approval_stage_id");
                            pendingStageCode = rs.getString("stage_code");
                            pendingStageType = rs.getString("stage_type");
                            pendingStageDeptName = rs.getString("department_name");
                        }
                    }
                }
            }

            return new TicketWorkflowContext(
                    receivingDeptId, categoryName, revNum, submittedAt,
                    slaTargetSeconds, slaBase, slaEffective, reqSigs, recSigs,
                    cycleNum, cycleStatus, pendingStageId, pendingStageCode,
                    pendingStageType, pendingStageDeptName,
                    assigneeName, assignedByName, assignedAt, assignmentReason);
        }
    }

    public List<AttachmentSummary> findAttachments(long ticketId) throws SQLException {
        String sql = """
                SELECT a.attachment_id, a.original_filename, a.media_type, a.file_size_bytes,
                       u.full_name AS uploaded_by_name, a.uploaded_at
                FROM ticket_attachments a
                JOIN users u ON u.user_id = a.uploaded_by_user_id
                WHERE a.ticket_id = ?
                ORDER BY a.uploaded_at ASC, a.attachment_id ASC
                """;
        List<AttachmentSummary> items = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new AttachmentSummary(
                            rs.getLong("attachment_id"),
                            rs.getString("original_filename"),
                            rs.getString("media_type"),
                            rs.getLong("file_size_bytes"),
                            rs.getString("uploaded_by_name"),
                            rs.getTimestamp("uploaded_at")));
                }
            }
        }
        return List.copyOf(items);
    }

    public List<ApprovalDecisionRecord> findApprovalDecisions(long ticketId) throws SQLException {
        String sql = """
                SELECT cycle.cycle_number, stage.stage_code, stage.stage_type, d.department_name,
                       dec_row.decision, dec_row.decision_remark, approver.full_name AS approver_name,
                       dec_row.decided_at
                FROM ticket_approval_decisions dec_row
                JOIN ticket_approval_stages stage ON stage.ticket_approval_stage_id = dec_row.ticket_approval_stage_id
                JOIN approval_cycles cycle ON cycle.approval_cycle_id = stage.approval_cycle_id
                JOIN departments d ON d.department_id = stage.department_id
                JOIN users approver ON approver.user_id = dec_row.approver_user_id
                WHERE dec_row.ticket_id = ?
                ORDER BY cycle.cycle_number ASC, stage.stage_order ASC, dec_row.decided_at ASC
                """;
        List<ApprovalDecisionRecord> records = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    records.add(new ApprovalDecisionRecord(
                            rs.getInt("cycle_number"),
                            rs.getString("stage_code"),
                            rs.getString("stage_type"),
                            rs.getString("department_name"),
                            rs.getString("decision"),
                            rs.getString("decision_remark"),
                            rs.getString("approver_name"),
                            rs.getTimestamp("decided_at")));
                }
            }
        }
        return List.copyOf(records);
    }

    public List<EligibleAssignee> findEligibleAssignees(long departmentId) throws SQLException {
        String sql = """
                SELECT u.user_id, u.full_name, u.email,
                       ura.role_code, ura.role_assignment_id,
                       (SELECT COUNT(*) FROM ticket_assignments ta
                        WHERE ta.assignee_user_id = u.user_id AND ta.ended_at IS NULL) AS ongoing_count,
                       (SELECT COUNT(*) FROM ticket_assignments ta
                        WHERE ta.assignee_user_id = u.user_id AND ta.ended_at IS NOT NULL) AS completed_count
                FROM user_role_assignments ura
                JOIN users u ON u.user_id = ura.user_id
                WHERE ura.department_id = ?
                  AND ura.scope_type = 'DEPARTMENT'
                  AND ura.role_code IN ('TECHNICIAN', 'EMPLOYEE')
                  AND ura.revoked_at IS NULL
                  AND ura.assigned_at <= UTC_TIMESTAMP(6)
                  AND (ura.valid_until IS NULL OR ura.valid_until > UTC_TIMESTAMP(6))
                  AND u.account_status = 'ACTIVE'
                ORDER BY FIELD(ura.role_code, 'TECHNICIAN', 'EMPLOYEE'), ongoing_count ASC, u.full_name ASC
                """;
        List<EligibleAssignee> result = new ArrayList<>();
        Set<Long> seenUsers = new java.util.HashSet<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, departmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long uid = rs.getLong("user_id");
                    if (seenUsers.add(uid)) {
                        result.add(new EligibleAssignee(
                                uid,
                                rs.getString("full_name"),
                                rs.getString("email"),
                                rs.getString("role_code"),
                                rs.getLong("role_assignment_id"),
                                rs.getLong("ongoing_count"),
                                rs.getLong("completed_count")));
                    }
                }
            }
        }
        return List.copyOf(result);
    }

    // --- Transactional locking & mutation helpers (used inside Service transactions) ---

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
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, departmentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                long hodId = rs.getLong(1);
                if (rs.next()) {
                    throw new SQLException(
                            "More than one active HoD is configured for the receiving department.");
                }
                return hodId;
            }
        }
    }

    public LockedTicket lockTicket(Connection connection, long ticketId) throws SQLException {
        String sql = """
                SELECT ticket_id, ticket_number, requesting_department_id, receiving_department_id,
                       requester_user_id, current_status
                FROM tickets
                WHERE ticket_id = ?
                FOR UPDATE
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new LockedTicket(
                        rs.getLong("ticket_id"),
                        rs.getString("ticket_number"),
                        rs.getLong("requesting_department_id"),
                        rs.getLong("receiving_department_id"),
                        rs.getLong("requester_user_id"),
                        rs.getString("current_status"));
            }
        }
    }

    public LockedStage lockApprovalStage(Connection connection, long ticketId, long stageId) throws SQLException {
        String sql = """
                SELECT s.ticket_approval_stage_id, s.approval_cycle_id, s.department_id,
                       s.stage_code, s.stage_status, c.cycle_number, c.cycle_status
                FROM ticket_approval_stages s
                JOIN approval_cycles c ON c.approval_cycle_id = s.approval_cycle_id
                WHERE s.ticket_approval_stage_id = ? AND s.ticket_id = ?
                FOR UPDATE
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, stageId);
            ps.setLong(2, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new LockedStage(
                        rs.getLong("ticket_approval_stage_id"),
                        rs.getLong("approval_cycle_id"),
                        rs.getLong("department_id"),
                        rs.getString("stage_code"),
                        rs.getString("stage_status"),
                        rs.getInt("cycle_number"),
                        rs.getString("cycle_status"));
            }
        }
    }

    public Long findActiveDepartmentRoleAssignmentId(Connection connection, long userId,
                                                     long departmentId, String... roleCodes)
            throws SQLException {
        String sql = """
                SELECT ura.role_assignment_id
                FROM user_role_assignments ura
                JOIN users u ON u.user_id = ura.user_id
                WHERE ura.user_id = ?
                  AND ura.scope_type = 'DEPARTMENT'
                  AND ura.department_id = ?
                  AND ura.role_code IN (%s)
                  AND ura.revoked_at IS NULL
                  AND ura.assigned_at <= UTC_TIMESTAMP(6)
                  AND (ura.valid_until IS NULL OR ura.valid_until > UTC_TIMESTAMP(6))
                  AND u.account_status = 'ACTIVE'
                ORDER BY FIELD(ura.role_code, %s)
                LIMIT 1
                """.formatted(placeholders(roleCodes.length), placeholders(roleCodes.length));
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, departmentId);
            int idx = 3;
            for (String role : roleCodes) {
                ps.setString(idx++, role);
            }
            for (String role : roleCodes) {
                ps.setString(idx++, role);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    public long insertApprovalDecision(Connection connection, long stageId, long ticketId,
                                       long approverUserId, long roleAssignmentId,
                                       String decision, String remarks, Instant decidedAt)
            throws SQLException {
        String sql = """
                INSERT INTO ticket_approval_decisions
                    (ticket_approval_stage_id, ticket_id, approver_user_id, actor_role_assignment_id,
                     decision, decision_remark, decided_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(
                sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, stageId);
            ps.setLong(2, ticketId);
            ps.setLong(3, approverUserId);
            ps.setLong(4, roleAssignmentId);
            ps.setString(5, decision);
            if (remarks == null || remarks.isBlank()) {
                ps.setNull(6, Types.VARCHAR);
            } else {
                ps.setString(6, remarks.trim());
            }
            ps.setTimestamp(7, Timestamp.from(decidedAt));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The approval decision ID was not returned.");
                }
                return keys.getLong(1);
            }
        }
    }

    public void updateStageStatus(Connection connection, long stageId, String status) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE ticket_approval_stages SET stage_status = ? WHERE ticket_approval_stage_id = ?")) {
            ps.setString(1, status);
            ps.setLong(2, stageId);
            ps.executeUpdate();
        }
    }

    public int countPendingStages(Connection connection, long cycleId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM ticket_approval_stages WHERE approval_cycle_id = ? AND stage_status = 'PENDING'")) {
            ps.setLong(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public void closeApprovalCycle(Connection connection, long cycleId, String status, Instant closedAt)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE approval_cycles SET cycle_status = ?, closed_at = ? WHERE approval_cycle_id = ?")) {
            ps.setString(1, status);
            ps.setTimestamp(2, Timestamp.from(closedAt));
            ps.setLong(3, cycleId);
            ps.executeUpdate();
        }
    }

    public void updateTicketStatus(Connection connection, long ticketId, String newStatus, Instant updatedAt)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE tickets SET current_status = ?, updated_at = ? WHERE ticket_id = ?")) {
            ps.setString(1, newStatus);
            ps.setTimestamp(2, Timestamp.from(updatedAt));
            ps.setLong(3, ticketId);
            ps.executeUpdate();
        }
    }

    public boolean isPhysicalGateSatisfied(Connection connection, long ticketId) throws SQLException {
        String sql = """
                SELECT physical_document_required, gate_status
                FROM ticket_document_requirements
                WHERE ticket_id = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return true;
                }
                boolean required = rs.getBoolean("physical_document_required");
                String gateStatus = rs.getString("gate_status");
                return !required || "SATISFIED".equals(gateStatus);
            }
        }
    }

    public boolean hasActiveAssignment(Connection connection, long ticketId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM ticket_assignments WHERE ticket_id = ? AND ended_at IS NULL LIMIT 1")) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void insertAssignment(Connection connection, long ticketId, long departmentId,
                                 long assigneeUserId, long assigneeRoleAssignmentId,
                                 long assignedByUserId, long assigningRoleAssignmentId,
                                 Instant assignedAt, String reason) throws SQLException {
        String sql = """
                INSERT INTO ticket_assignments
                    (ticket_id, department_id, assignee_user_id, assignee_role_assignment_id,
                     assigned_by_user_id, assigning_role_assignment_id, assigned_at, assignment_reason)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            ps.setLong(2, departmentId);
            ps.setLong(3, assigneeUserId);
            ps.setLong(4, assigneeRoleAssignmentId);
            ps.setLong(5, assignedByUserId);
            ps.setLong(6, assigningRoleAssignmentId);
            ps.setTimestamp(7, Timestamp.from(assignedAt));
            if (reason == null || reason.isBlank()) {
                ps.setNull(8, Types.VARCHAR);
            } else {
                ps.setString(8, reason.trim());
            }
            ps.executeUpdate();
        }
    }

    public void insertStatusHistory(Connection connection, long ticketId, long actorUserId,
                                    String eventCode, String previousStatus, String newStatus,
                                    String reason, Instant happenedAt) throws SQLException {
        String sql = """
                INSERT INTO ticket_status_history
                    (ticket_id, actor_user_id, event_code, previous_status, new_status, reason, happened_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            ps.setLong(2, actorUserId);
            ps.setString(3, eventCode);
            ps.setString(4, previousStatus);
            ps.setString(5, newStatus);
            if (reason == null || reason.isBlank()) {
                ps.setNull(6, Types.VARCHAR);
            } else {
                ps.setString(6, reason.trim());
            }
            ps.setTimestamp(7, Timestamp.from(happenedAt));
            ps.executeUpdate();
        }
    }

    public void insertAuditEvent(Connection connection, long actorUserId, String eventCode,
                                 String entityType, long entityId,
                                 String previousStatus, String newStatus,
                                 String remarks, Instant happenedAt) throws SQLException {
        String sql = """
                INSERT INTO system_audit_events
                    (actor_user_id, event_code, entity_type, entity_id,
                     previous_value, new_value, remarks, happened_at)
                VALUES (?, ?, ?, ?, JSON_OBJECT('status', ?), JSON_OBJECT('status', ?), ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, actorUserId);
            ps.setString(2, eventCode);
            ps.setString(3, entityType);
            ps.setLong(4, entityId);
            ps.setString(5, previousStatus);
            ps.setString(6, newStatus);
            if (remarks == null || remarks.isBlank()) {
                ps.setNull(7, Types.VARCHAR);
            } else {
                ps.setString(7, remarks.trim());
            }
            ps.setTimestamp(8, Timestamp.from(happenedAt));
            ps.executeUpdate();
        }
    }

    public void insertNotification(Connection connection, long recipientUserId, long ticketId,
                                   String type, String title, String message, Instant createdAt)
            throws SQLException {
        String sql = """
                INSERT INTO notifications
                    (recipient_user_id, ticket_id, notification_type, title, message, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, recipientUserId);
            ps.setLong(2, ticketId);
            ps.setString(3, type);
            ps.setString(4, title);
            ps.setString(5, message);
            ps.setTimestamp(6, Timestamp.from(createdAt));
            ps.executeUpdate();
        }
    }

    private static int bindLongs(PreparedStatement ps, List<Long> values, int startIdx) throws SQLException {
        int idx = startIdx;
        for (Long value : values) {
            ps.setLong(idx++, value);
        }
        return idx;
    }

    private static int bindObjects(PreparedStatement ps, List<Object> values, int startIdx) throws SQLException {
        int idx = startIdx;
        for (Object value : values) {
            if (value instanceof Long l) {
                ps.setLong(idx++, l);
            } else if (value instanceof Integer i) {
                ps.setInt(idx++, i);
            } else {
                ps.setString(idx++, String.valueOf(value));
            }
        }
        return idx;
    }

    private static String placeholders(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    public record LockedTicket(long ticketId, String ticketNumber, long requestingDepartmentId,
                               long receivingDepartmentId, long requesterUserId, String currentStatus) {
    }

    public record LockedStage(long stageId, long approvalCycleId, long departmentId, String stageCode,
                              String stageStatus, int cycleNumber, String cycleStatus) {
    }

    public record BatchItemSnapshot(long ticketId, String ticketNumber, String ticketStatus,
                                    Timestamp ticketUpdatedAt, String priorityCode, long ticketRevisionId,
                                    long stageId, long departmentId, String stageStatus,
                                    int cycleNumber, String cycleStatus) {
    }
}
