package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.AccountDao;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.TicketDao;
import com.eitms.model.ApprovalQueueFilter;
import com.eitms.model.ApprovalQueueItem;
import com.eitms.model.EligibleAssignee;
import com.eitms.model.HodDashboardStats;
import com.eitms.model.TicketPage;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.security.TicketVisibility;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HodWorkflowIntegrationTest {
    private static DatabaseConnectionProvider provider;
    private static AccountDao accountDao;
    private static HodWorkflowDao hodDao;
    private static TicketDao ticketDao;

    @BeforeAll
    static void initDatabase() {
        provider = DatabaseConnectionProvider.fromEnvironment();
        Assumptions.assumeTrue(provider.isConfigured(), "External db.properties not configured; skipping DB tests.");
        accountDao = new AccountDao(provider);
        hodDao = new HodWorkflowDao(provider);
        ticketDao = new TicketDao(provider);
    }

    @Test
    void hodCanViewOwnDepartmentQueueAndCannotViewOtherDepartmentTickets() throws Exception {
        AccessContext opsHod = accountDao.loadAccessContext(101L);
        AccessContext finHod = accountDao.loadAccessContext(201L);
        AccessContext admin = accountDao.loadAccessContext(1L);

        assertTrue(admin.departmentsForRole("HOD").isEmpty(), "Admin must not hold department HOD role automatically.");

        HodDashboardStats stats = hodDao.hodDashboardStats(opsHod.departmentsForRole("HOD"));

        TicketPage<ApprovalQueueItem> queue = hodDao.findApprovalQueue(
                opsHod.departmentsForRole("HOD"),
                ApprovalQueueFilter.from("", "", "", "", "", ""),
                1);
        assertEquals(stats.getPendingApprovals(), queue.getTotalRecords());

        assertNull(ticketDao.findVisibleTicket(2004L, TicketVisibility.from(201L, finHod)));
        assertNotNull(ticketDao.findVisibleTicket(2004L, TicketVisibility.from(101L, opsHod)));
    }

    @Test
    void bulkBatchItemUsesTheIndividualDecisionTransactionForApprovalAndRejection() throws Exception {
        PendingApprovalFixture fixture = findPendingApprovalFixture();
        Assumptions.assumeTrue(fixture != null,
                "No pending approval stage is available in the shared validation database.");
        SessionUser actor = accountDao.findActiveUser(fixture.hodUserId()).orElseThrow();
        AccessContext access = accountDao.loadAccessContext(fixture.hodUserId());
        HodApprovalService approvalService = new HodApprovalService(provider, hodDao);
        exerciseBatchDecision(approvalService, fixture, actor, access, "APPROVED", "Approved in test");
        exerciseBatchDecision(approvalService, fixture, actor, access, "REJECTED", "Rejected in test");
    }

    @Test
    void decisionServiceRejectsStaleCyclesAndCrossDepartmentHods() throws Exception {
        PendingApprovalFixture fixture = findPendingApprovalFixture();
        Assumptions.assumeTrue(fixture != null,
                "No pending approval stage is available in the shared validation database.");
        HodApprovalService approvalService = new HodApprovalService(provider, hodDao);
        SessionUser actor = accountDao.findActiveUser(fixture.hodUserId()).orElseThrow();
        AccessContext access = accountDao.loadAccessContext(fixture.hodUserId());
        try (Connection connection = provider.getConnection()) {
            connection.setAutoCommit(false);
            HodWorkflowDao.BatchItemSnapshot snapshot =
                    hodDao.findBatchItemSnapshot(fixture.ticketId(), fixture.stageId());
            assertThrows(WorkflowActionException.class, () -> approvalService.decideInTransaction(
                    connection, actor, access, fixture.ticketId(), fixture.stageId(),
                    snapshot.cycleNumber() + 1, "APPROVED", ""));
            connection.rollback();
        }

        Long otherHodId = findOtherDepartmentHod(fixture.departmentId());
        Assumptions.assumeTrue(otherHodId != null,
                "No other department HoD account is available for scope testing.");
        SessionUser otherHod = accountDao.findActiveUser(otherHodId).orElseThrow();
        AccessContext otherAccess = accountDao.loadAccessContext(otherHodId);
        try (Connection connection = provider.getConnection()) {
            connection.setAutoCommit(false);
            assertThrows(SecurityException.class, () -> approvalService.decideInTransaction(
                    connection, otherHod, otherAccess, fixture.ticketId(), fixture.stageId(),
                    1, "APPROVED", ""));
            connection.rollback();
        }
    }

    private Long findOtherDepartmentHod(long departmentId) throws Exception {
        String sql = """
                SELECT ura.user_id
                FROM user_role_assignments ura
                JOIN users u ON u.user_id = ura.user_id
                WHERE ura.role_code = 'HOD'
                  AND ura.scope_type = 'DEPARTMENT'
                  AND ura.department_id <> ?
                  AND ura.revoked_at IS NULL
                  AND ura.assigned_at <= UTC_TIMESTAMP(6)
                  AND (ura.valid_until IS NULL OR ura.valid_until > UTC_TIMESTAMP(6))
                  AND u.account_status = 'ACTIVE'
                ORDER BY ura.department_id, ura.user_id
                LIMIT 1
                """;
        try (Connection connection = provider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, departmentId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong("user_id") : null;
            }
        }
    }

    private void exerciseBatchDecision(HodApprovalService approvalService, PendingApprovalFixture fixture,
                                       SessionUser actor, AccessContext access,
                                       String decision, String remarks) throws Exception {
        try (Connection conn = provider.getConnection()) {
            conn.setAutoCommit(false);
            try {
                HodWorkflowDao.LockedTicket ticket = hodDao.lockTicket(conn, fixture.ticketId());
                HodWorkflowDao.BatchItemSnapshot snapshot =
                        hodDao.findBatchItemSnapshot(fixture.ticketId(), fixture.stageId());
                assertNotNull(snapshot);
                assertEquals("PENDING_HOD_APPROVAL", ticket.currentStatus());
                int auditBefore = countWhere(conn, "system_audit_events",
                        "entity_id = " + fixture.ticketId() + " AND event_code = 'TICKET_APPROVAL_"
                                + decision + "'");
                int notificationBefore = countWhere(conn, "notifications",
                        "ticket_id = " + fixture.ticketId());
                Instant selectedAt = Instant.now();
                long batchId = hodDao.createApprovalBatch(
                        conn, actor.getUserId(), fixture.departmentId(), remarks, selectedAt);
                long batchItemId = hodDao.insertApprovalBatchItem(
                        conn, batchId, snapshot, "ELIGIBLE", null, "PENDING", selectedAt, null);

                var outcome = approvalService.decideInTransaction(conn, actor, access,
                        fixture.ticketId(), fixture.stageId(), snapshot.cycleNumber(), decision, remarks);
                hodDao.completeApprovalBatchItem(conn, batchItemId, outcome.decisionId(), Instant.now());
                hodDao.finishApprovalBatch(conn, batchId, "COMPLETED", Instant.now());

                assertEquals(auditBefore + 1, countWhere(conn, "system_audit_events",
                        "entity_id = " + fixture.ticketId() + " AND event_code = 'TICKET_APPROVAL_"
                                + decision + "'"));
                assertEquals(notificationBefore + 1, countWhere(conn, "notifications",
                        "ticket_id = " + fixture.ticketId()));
                assertEquals(1, countWhere(conn, "approval_batch_items",
                        "approval_batch_item_id = " + batchItemId
                                + " AND outcome = 'SUCCESS' AND approval_decision_id = " + outcome.decisionId()));
                assertThrows(WorkflowActionException.class, () -> approvalService.decideInTransaction(
                        conn, actor, access, fixture.ticketId(), fixture.stageId(),
                        snapshot.cycleNumber(), decision, remarks));
            } finally {
                conn.rollback();
            }
        }
    }

    @Test
    void rejectionAndAssignmentEnforcePhysicalGateAndDepartmentAndStatusRules() throws Exception {
        // Ticket 2002 is APPROVED but physical_document_required=TRUE and gate_status=PENDING
        try (Connection conn = provider.getConnection()) {
            conn.setAutoCommit(false);
            try {
                assertFalse(hodDao.isPhysicalGateSatisfied(conn, 2002L),
                        "Ticket 2002 has pending physical documentation gate and must block assignment.");

                // Ticket 2008 is APPROVED and NOT_REQUIRED; eligible dept 10 assignees exist
                assertTrue(hodDao.isPhysicalGateSatisfied(conn, 2008L));
                List<EligibleAssignee> eligible = hodDao.findEligibleAssignees(10L);
                assertFalse(eligible.isEmpty());
                // Cross-dept technician 303 (dept 30) must NOT be eligible for dept 10
                assertNull(hodDao.findActiveDepartmentRoleAssignmentId(conn, 303L, 10L, "TECHNICIAN", "EMPLOYEE"));
                // Admin 1 must NOT be eligible for dept 10 assignment
                assertNull(hodDao.findActiveDepartmentRoleAssignmentId(conn, 1L, 10L, "TECHNICIAN", "EMPLOYEE"));

                // Assign ticket 2008 to technician 103 in rolled-back transaction
                Long hodRoleId = hodDao.findActiveDepartmentRoleAssignmentId(conn, 101L, 10L, "HOD");
                Long techRoleId = hodDao.findActiveDepartmentRoleAssignmentId(conn, 103L, 10L, "TECHNICIAN", "EMPLOYEE");
                assertNotNull(techRoleId);

                Instant now = Instant.now();
                hodDao.insertAssignment(conn, 2008L, 10L, 103L, techRoleId, 101L, hodRoleId, now, "Assign test");
                hodDao.updateTicketStatus(conn, 2008L, "ASSIGNED", now);
                hodDao.insertStatusHistory(conn, 2008L, 101L, "TICKET_ASSIGNED", "APPROVED", "ASSIGNED", "Assign test", now);
                hodDao.insertAuditEvent(conn, 101L, "TICKET_ASSIGNED", "TICKET", 2008L, "APPROVED", "ASSIGNED", "Assign test", now);
                hodDao.insertNotification(conn, 103L, 2008L, "TICKET_ASSIGNED", "Assigned", "Assigned to you", now);

                assertTrue(hodDao.hasActiveAssignment(conn, 2008L));
                assertEquals(1, countWhere(conn, "system_audit_events", "entity_id = 2008 AND event_code = 'TICKET_ASSIGNED'"));
            } finally {
                conn.rollback();
            }
        }

        // Verify rollback left ticket 2008 as APPROVED and unassigned
        try (Connection conn = provider.getConnection()) {
            assertFalse(hodDao.hasActiveAssignment(conn, 2008L));
            HodWorkflowDao.LockedTicket afterRollback = hodDao.lockTicket(conn, 2008L);
            assertEquals("APPROVED", afterRollback.currentStatus());
        }
    }

    private static int countWhere(Connection conn, String table, String where) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM " + table + " WHERE " + where);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private PendingApprovalFixture findPendingApprovalFixture() throws Exception {
        String sql = """
                SELECT t.ticket_id, stage.ticket_approval_stage_id, stage.department_id,
                       ura.user_id AS hod_user_id
                FROM ticket_approval_stages stage
                JOIN approval_cycles cycle ON cycle.approval_cycle_id = stage.approval_cycle_id
                JOIN tickets t ON t.ticket_id = stage.ticket_id
                JOIN user_role_assignments ura
                  ON ura.department_id = stage.department_id
                 AND ura.role_code = 'HOD'
                 AND ura.scope_type = 'DEPARTMENT'
                 AND ura.revoked_at IS NULL
                 AND ura.assigned_at <= UTC_TIMESTAMP(6)
                 AND (ura.valid_until IS NULL OR ura.valid_until > UTC_TIMESTAMP(6))
                JOIN users u ON u.user_id = ura.user_id AND u.account_status = 'ACTIVE'
                WHERE stage.stage_status = 'PENDING'
                  AND cycle.cycle_status = 'OPEN'
                  AND t.current_status = 'PENDING_HOD_APPROVAL'
                ORDER BY stage.created_at, stage.ticket_approval_stage_id
                LIMIT 1
                """;
        try (Connection connection = provider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
                return null;
            }
            return new PendingApprovalFixture(
                    result.getLong("ticket_id"),
                    result.getLong("ticket_approval_stage_id"),
                    result.getLong("department_id"),
                    result.getLong("hod_user_id"));
        }
    }

    private record PendingApprovalFixture(long ticketId, long stageId, long departmentId, long hodUserId) {
    }
}
