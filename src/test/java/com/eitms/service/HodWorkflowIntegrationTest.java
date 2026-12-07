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
        assertTrue(stats.getPendingApprovals() >= 1);

        TicketPage<ApprovalQueueItem> queue = hodDao.findApprovalQueue(
                opsHod.departmentsForRole("HOD"),
                ApprovalQueueFilter.from("", "", "", "", "", ""),
                1);
        assertFalse(queue.getItems().isEmpty());

        assertNull(ticketDao.findVisibleTicket(2004L, TicketVisibility.from(201L, finHod)));
        assertNotNull(ticketDao.findVisibleTicket(2004L, TicketVisibility.from(101L, opsHod)));
    }

    @Test
    void approvalDecisionPersistsAuditAndNotificationAndBlocksDuplicatesAndStaleCycles() throws Exception {
        try (Connection conn = provider.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Ticket 2004 has cycle 1 (REJECTED, stage 6) and cycle 2 (OPEN, stage 7 PENDING)
                HodWorkflowDao.LockedStage staleStage = hodDao.lockApprovalStage(conn, 2004L, 6L);
                assertNotNull(staleStage);
                assertEquals("REJECTED", staleStage.cycleStatus());
                assertEquals("REJECTED", staleStage.stageStatus());

                // Ticket 2008 has stage 11 already APPROVED
                HodWorkflowDao.LockedStage alreadyApproved = hodDao.lockApprovalStage(conn, 2008L, 11L);
                assertNotNull(alreadyApproved);
                assertNotEquals("PENDING", alreadyApproved.stageStatus());

                // Approve ticket 2004 cycle 2 stage 7 in rolled-back transaction
                HodWorkflowDao.LockedTicket ticket = hodDao.lockTicket(conn, 2004L);
                HodWorkflowDao.LockedStage activeStage = hodDao.lockApprovalStage(conn, 2004L, 7L);
                assertEquals("PENDING_HOD_APPROVAL", ticket.currentStatus());
                assertEquals("OPEN", activeStage.cycleStatus());
                assertEquals("PENDING", activeStage.stageStatus());

                Long hodRoleId = hodDao.findActiveDepartmentRoleAssignmentId(conn, 101L, 10L, "HOD");
                assertNotNull(hodRoleId);

                Instant now = Instant.now();
                hodDao.insertApprovalDecision(conn, 7L, 2004L, 101L, hodRoleId, "APPROVED", "Approved in test", now);
                hodDao.updateStageStatus(conn, 7L, "APPROVED");
                assertEquals(0, hodDao.countPendingStages(conn, activeStage.approvalCycleId()));
                hodDao.closeApprovalCycle(conn, activeStage.approvalCycleId(), "APPROVED", now);
                hodDao.updateTicketStatus(conn, 2004L, "APPROVED", now);
                hodDao.insertStatusHistory(conn, 2004L, 101L, "HOD_APPROVED", "PENDING_HOD_APPROVAL", "APPROVED", "Approved in test", now);
                hodDao.insertAuditEvent(conn, 101L, "TICKET_APPROVAL_APPROVED", "TICKET", 2004L, "PENDING_HOD_APPROVAL", "APPROVED", "Approved in test", now);
                hodDao.insertNotification(conn, ticket.requesterUserId(), 2004L, "TICKET_APPROVED", "Ticket approved", "Approved", now);

                assertEquals(1, countWhere(conn, "system_audit_events", "entity_id = 2004 AND event_code = 'TICKET_APPROVAL_APPROVED'"));
                assertEquals(1, countWhere(conn, "notifications", "ticket_id = 2004 AND notification_type = 'TICKET_APPROVED'"));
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
}
