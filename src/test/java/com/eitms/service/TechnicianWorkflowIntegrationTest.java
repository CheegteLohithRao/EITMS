package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.AccountDao;
import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.model.TechnicianQueueFilter;
import com.eitms.model.TechnicianQueueItem;
import com.eitms.model.TechnicianTicketDetails;
import com.eitms.model.TechnicianDashboardStats;
import com.eitms.model.TicketPage;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TechnicianWorkflowIntegrationTest {
    private static final long SEEDED_TECHNICIAN_ID = 103L;
    private static DatabaseConnectionProvider provider;
    private static TechnicianWorkflowDao technicianDao;
    private static TechnicianWorkflowService service;
    private static SessionUser technician;
    private static AccessContext access;

    @BeforeAll
    static void initializeDatabase() throws Exception {
        provider = DatabaseConnectionProvider.fromEnvironment();
        Assumptions.assumeTrue(provider.isConfigured(),
                "External db.properties not configured; skipping database integration tests.");
        AccountDao accountDao = new AccountDao(provider);
        technician = accountDao.findActiveUser(SEEDED_TECHNICIAN_ID).orElse(null);
        Assumptions.assumeTrue(technician != null, "Seeded technician account is unavailable.");
        access = accountDao.loadAccessContext(SEEDED_TECHNICIAN_ID);
        Assumptions.assumeTrue(!access.departmentsForRole("TECHNICIAN").isEmpty(),
                "Seeded technician has no active department technician role.");
        technicianDao = new TechnicianWorkflowDao(provider);
        service = new TechnicianWorkflowService(provider,
                new com.eitms.dao.HodWorkflowDao(provider), technicianDao);
    }

    @Test
    void queueAndTicketDetailsRemainScopedToTheLoggedInTechnician() throws Exception {
        Set<Long> departments = access.departmentsForRole("TECHNICIAN");
        TicketPage<TechnicianQueueItem> queue = technicianDao.findQueue(SEEDED_TECHNICIAN_ID, departments,
                TechnicianQueueFilter.from("", "", "", "", "", ""), 1);
        for (TechnicianQueueItem item : queue.getItems()) {
            assertTrue(hasActiveAssignment(SEEDED_TECHNICIAN_ID, item.getTicketId(), departments),
                    "Queue must contain only tickets currently assigned to this technician.");
        }
        TechnicianDashboardStats dashboard = technicianDao.dashboardStats(SEEDED_TECHNICIAN_ID, departments);
        assertEquals(dashboard.getInProgress(), technicianDao.findQueue(
                SEEDED_TECHNICIAN_ID, departments,
                TechnicianQueueFilter.from("", "IN_PROGRESS", "", "", "", ""), 1).getTotalRecords());
        assertEquals(dashboard.getCriticalAssignments(), technicianDao.findQueue(
                SEEDED_TECHNICIAN_ID, departments,
                TechnicianQueueFilter.from("", "", "P1", "", "", ""), 1).getTotalRecords());
        assertEquals(dashboard.getHighAssignments(), technicianDao.findQueue(
                SEEDED_TECHNICIAN_ID, departments,
                TechnicianQueueFilter.from("", "", "P2", "", "", ""), 1).getTotalRecords());
        technicianDao.recentWorkActivity(SEEDED_TECHNICIAN_ID, departments);

        TicketAssignmentFixture ownAssignment = findOwnInProgressAssignment();
        if (ownAssignment != null) {
            TechnicianTicketDetails ownDetails = technicianDao.findDetails(
                    ownAssignment.ticketId(), SEEDED_TECHNICIAN_ID, access);
            assertNotNull(ownDetails);
            assertTrue(ownDetails.isCurrentAssignmentForUser());
        }

        TicketAssignmentFixture anotherTechnician = findAssignmentForAnotherTechnician(departments);
        Assumptions.assumeTrue(anotherTechnician != null,
                "No other active assignment is available for an IDOR-scope check.");
        assertNull(technicianDao.findDetails(anotherTechnician.ticketId(), SEEDED_TECHNICIAN_ID, access),
                "A technician must not see another technician's private workflow details.");
    }

    @Test
    void staleAndOtherTechnicianActionsAreRejectedWithoutChangingTicketState() throws Exception {
        TicketAssignmentFixture ownInProgress = findOwnInProgressAssignment();
        Assumptions.assumeTrue(ownInProgress != null,
                "No in-progress assignment is available to verify stale-start rejection.");

        assertThrows(WorkflowActionException.class, () -> service.startWork(
                technician, access, ownInProgress.ticketId(), ownInProgress.assignmentId()));

        TicketAssignmentFixture anotherTechnician = findAssignmentForAnotherTechnician(
                access.departmentsForRole("TECHNICIAN"));
        Assumptions.assumeTrue(anotherTechnician != null,
                "No other active assignment is available to verify assignee enforcement.");
        assertThrows(SecurityException.class, () -> service.accept(
                technician, access, anotherTechnician.ticketId(), anotherTechnician.assignmentId()));
    }

    @Test
    void workLogHistoryAndAuditAreAtomicWhenADatabaseWriteFails() throws Exception {
        TicketAssignmentFixture assignment = findOwnInProgressAssignment();
        Assumptions.assumeTrue(assignment != null,
                "No in-progress assignment is available for a rollback-only work-log test.");

        long workLogsBefore = countForTicket("ticket_work_logs", "ticket_id", assignment.ticketId());
        long historyBefore = countHistory(assignment.ticketId(), "TECHNICIAN_WORK_LOGGED");
        long auditBefore = countAudit(assignment.ticketId(), "TECHNICIAN_WORK_LOGGED");
        try (Connection connection = provider.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Instant now = Instant.now();
                long responsibilityId = technicianDao.ensureResponsibility(connection,
                        assignment.ticketId(), assignment.assignmentId(), SEEDED_TECHNICIAN_ID, now);
                long logId = technicianDao.insertWorkLog(connection, assignment.ticketId(),
                        responsibilityId, SEEDED_TECHNICIAN_ID,
                        "Rollback-only integration test work log", now, now, now);
                technicianDao.insertHistory(connection, assignment.ticketId(), SEEDED_TECHNICIAN_ID,
                        "TECHNICIAN_WORK_LOGGED", "IN_PROGRESS", "IN_PROGRESS",
                        "Rollback-only integration test", assignment.assignmentId(), logId, now);
                technicianDao.insertAudit(connection, SEEDED_TECHNICIAN_ID, assignment.ticketId(),
                        "TECHNICIAN_WORK_LOGGED", "IN_PROGRESS", "IN_PROGRESS",
                        "Rollback-only integration test", assignment.assignmentId(), now);

                assertEquals(workLogsBefore + 1,
                        countForTicket(connection, "ticket_work_logs", "ticket_id", assignment.ticketId()));
                assertEquals(historyBefore + 1,
                        countHistory(connection, assignment.ticketId(), "TECHNICIAN_WORK_LOGGED"));
                assertEquals(auditBefore + 1,
                        countAudit(connection, assignment.ticketId(), "TECHNICIAN_WORK_LOGGED"));

                assertThrows(SQLException.class, () -> technicianDao.insertWorkLog(connection,
                        assignment.ticketId(), -1L, SEEDED_TECHNICIAN_ID,
                        "This insert must fail its responsibility foreign key", now, now, now));
            } finally {
                connection.rollback();
            }
        }

        assertEquals(workLogsBefore, countForTicket("ticket_work_logs", "ticket_id", assignment.ticketId()));
        assertEquals(historyBefore, countHistory(assignment.ticketId(), "TECHNICIAN_WORK_LOGGED"));
        assertEquals(auditBefore, countAudit(assignment.ticketId(), "TECHNICIAN_WORK_LOGGED"));
    }

    private static boolean hasActiveAssignment(long userId, long ticketId, Set<Long> departments)
            throws SQLException {
        String sql = """
                SELECT 1 FROM ticket_assignments a
                WHERE a.ticket_id = ? AND a.assignee_user_id = ? AND a.ended_at IS NULL
                  AND a.department_id IN (%s)
                LIMIT 1
                """.formatted(placeholders(departments.size()));
        try (Connection connection = provider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, ticketId);
            statement.setLong(2, userId);
            int index = 3;
            for (Long departmentId : departments.stream().sorted().toList()) {
                statement.setLong(index++, departmentId);
            }
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private static TicketAssignmentFixture findOwnInProgressAssignment() throws SQLException {
        String sql = """
                SELECT a.ticket_id, a.assignment_id, a.assignee_user_id, a.department_id
                FROM ticket_assignments a
                JOIN tickets t ON t.ticket_id = a.ticket_id
                WHERE a.assignee_user_id = ? AND a.ended_at IS NULL
                  AND t.current_status = 'IN_PROGRESS'
                ORDER BY a.assignment_id
                LIMIT 1
                """;
        try (Connection connection = provider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, SEEDED_TECHNICIAN_ID);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? fixture(result) : null;
            }
        }
    }

    private static TicketAssignmentFixture findAssignmentForAnotherTechnician(Set<Long> departments)
            throws SQLException {
        if (departments.isEmpty()) {
            return null;
        }
        String sql = """
                SELECT a.ticket_id, a.assignment_id, a.assignee_user_id, a.department_id
                FROM ticket_assignments a
                WHERE a.ended_at IS NULL AND a.assignee_user_id <> ?
                  AND a.department_id IN (%s)
                ORDER BY a.assignment_id
                LIMIT 1
                """.formatted(placeholders(departments.size()));
        try (Connection connection = provider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, SEEDED_TECHNICIAN_ID);
            int index = 2;
            for (Long departmentId : departments.stream().sorted().toList()) {
                statement.setLong(index++, departmentId);
            }
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? fixture(result) : null;
            }
        }
    }

    private static TicketAssignmentFixture fixture(ResultSet result) throws SQLException {
        return new TicketAssignmentFixture(result.getLong("ticket_id"),
                result.getLong("assignment_id"), result.getLong("assignee_user_id"),
                result.getLong("department_id"));
    }

    private static long countForTicket(String table, String column, long ticketId) throws SQLException {
        try (Connection connection = provider.getConnection()) {
            return countForTicket(connection, table, column, ticketId);
        }
    }

    private static long countForTicket(Connection connection, String table, String column, long ticketId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?")) {
            statement.setLong(1, ticketId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getLong(1);
            }
        }
    }

    private static long countHistory(long ticketId, String eventCode) throws SQLException {
        try (Connection connection = provider.getConnection()) {
            return countHistory(connection, ticketId, eventCode);
        }
    }

    private static long countHistory(Connection connection, long ticketId, String eventCode)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM ticket_status_history WHERE ticket_id = ? AND event_code = ?")) {
            statement.setLong(1, ticketId);
            statement.setString(2, eventCode);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getLong(1);
            }
        }
    }

    private static long countAudit(long ticketId, String eventCode) throws SQLException {
        try (Connection connection = provider.getConnection()) {
            return countAudit(connection, ticketId, eventCode);
        }
    }

    private static long countAudit(Connection connection, long ticketId, String eventCode)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM system_audit_events WHERE entity_type = 'TICKET' "
                        + "AND entity_id = ? AND event_code = ?")) {
            statement.setLong(1, ticketId);
            statement.setString(2, eventCode);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getLong(1);
            }
        }
    }

    private static String placeholders(int count) {
        return String.join(", ", java.util.Collections.nCopies(count, "?"));
    }

    private record TicketAssignmentFixture(long ticketId, long assignmentId, long assigneeUserId,
                                           long departmentId) {
    }
}
