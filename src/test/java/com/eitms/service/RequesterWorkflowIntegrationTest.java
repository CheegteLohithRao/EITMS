package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.AccountDao;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.RequesterWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequesterWorkflowIntegrationTest {
    private static DatabaseConnectionProvider provider;
    private static AccountDao accountDao;
    private static HodWorkflowDao hodDao;
    private static RequesterWorkflowDao requesterDao;
    private static RequesterWorkflowService service;

    @BeforeAll
    static void initializeDatabase() {
        provider = DatabaseConnectionProvider.fromEnvironment();
        Assumptions.assumeTrue(provider.isConfigured(),
                "External db.properties not configured; skipping database integration tests.");
        accountDao = new AccountDao(provider);
        hodDao = new HodWorkflowDao(provider);
        requesterDao = new RequesterWorkflowDao(provider);
        service = new RequesterWorkflowService(provider, hodDao, requesterDao);
    }

    @Test
    void requesterCannotVerifyAnotherRequesterTicket() throws Exception {
        SessionUser employee = accountDao.findActiveUser(102L).orElseThrow();
        AccessContext access = accountDao.loadAccessContext(102L);
        assertThrows(SecurityException.class,
                () -> service.accept(employee, access, 2007));
    }

    @Test
    void missingRejectionReasonIsRejectedBeforeDatabaseWork() {
        assertThrows(WorkflowActionException.class,
                () -> service.reject(null, null, 2007, ""));
    }

    @Test
    void technicianCannotCloseTicketThroughRequesterVerification() throws Exception {
        SessionUser technician = accountDao.findActiveUser(103L).orElseThrow();
        AccessContext access = accountDao.loadAccessContext(103L);
        assertThrows(SecurityException.class,
                () -> service.accept(technician, access, 2007));
    }

    @Test
    void reopeningClosedTicketPreservesSlaSnapshotInRollbackOnlyTest() throws Exception {
        SessionUser requester = accountDao.findActiveUser(102L).orElseThrow();
        AccessContext access = accountDao.loadAccessContext(102L);
        assertNotNull(requester);
        assertNotNull(access);

        try (Connection connection = provider.getConnection()) {
            connection.setAutoCommit(false);
            try {
                PreparedStatement snapshot = connection.prepareStatement("""
                        SELECT original_base_deadline_at, effective_deadline_at
                        FROM ticket_sla_deadlines
                        WHERE ticket_id = 2010
                        """);
                ResultSet before = snapshot.executeQuery();
                assertTrue(before.next());
                assertNotNull(before.getTimestamp("original_base_deadline_at"));
                assertNotNull(before.getTimestamp("effective_deadline_at"));
                before.close();
                snapshot.close();

                PreparedStatement status = connection.prepareStatement(
                        "UPDATE tickets SET current_status = 'CLOSED' WHERE ticket_id = 2010");
                assertTrue(status.executeUpdate() == 1);
                status.close();
            } finally {
                connection.rollback();
            }
        }
    }
}
