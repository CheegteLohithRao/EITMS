package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.SlaManagementDao;
import com.eitms.model.SlaDepartmentPerformance;
import com.eitms.model.SlaMonthlyTrend;
import com.eitms.model.SlaPriorityPerformance;
import com.eitms.model.SlaPolicyTarget;
import com.eitms.model.SlaStatus;
import com.eitms.model.SlaEscalationPolicy;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

public final class SlaManagementService {
    private final DatabaseConnectionProvider connections;
    private final SlaManagementDao slaDao;
    private final HodWorkflowDao hodDao;

    public SlaManagementService(DatabaseConnectionProvider connections,
                                SlaManagementDao slaDao,
                                HodWorkflowDao hodDao) {
        this.connections = connections;
        this.slaDao = slaDao;
        this.hodDao = hodDao;
    }

    public List<SlaPolicyTarget> listPolicies(SessionUser actor, AccessContext access)
            throws SQLException {
        requireAdmin(actor, access);
        return slaDao.listActivePolicies();
    }

    public void createPolicyVersion(SessionUser actor, AccessContext access,
                                    String policyCode, String description,
                                    long requestTypeId, String priorityCode,
                                    int targetSeconds)
            throws SQLException, WorkflowActionException {
        requireAdmin(actor, access);
        if (policyCode == null || policyCode.isBlank()) {
            throw new WorkflowActionException("A policy code is required.");
        }
        if (requestTypeId <= 0 || priorityCode == null
                || !List.of("P1", "P2", "P3", "P4").contains(priorityCode)) {
            throw new WorkflowActionException("A valid request type and priority are required.");
        }
        if (targetSeconds <= 0) {
            throw new WorkflowActionException("The SLA target must be greater than zero seconds.");
        }

        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                slaDao.createPolicyVersion(connection, actor.getUserId(),
                        policyCode.trim(), description == null ? "" : description.trim(),
                        requestTypeId, priorityCode, targetSeconds, Instant.now());
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public void adjustDeadline(SessionUser actor, AccessContext access, long ticketId,
                               int adjustmentSeconds, String reason)
            throws SQLException, WorkflowActionException {
        if (actor == null || access == null) {
            throw new SecurityException("Authentication is required.");
        }
        if (ticketId <= 0) {
            throw new WorkflowActionException("Ticket reference is invalid.");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new WorkflowActionException("An SLA adjustment reason is required.");
        }
        if (adjustmentSeconds <= 0) {
            throw new WorkflowActionException("SLA adjustment seconds must be positive.");
        }

        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                HodWorkflowDao.LockedTicket ticket = hodDao.lockTicket(connection, ticketId);
                if (ticket == null) {
                    throw new WorkflowActionException("Ticket could not be found.");
                }
                boolean admin = access.hasOrganizationRole("ADMIN");
                boolean hod = access.departmentsForRole("HOD").contains(
                        ticket.receivingDepartmentId())
                        && hodDao.findActiveDepartmentRoleAssignmentId(
                        connection, actor.getUserId(), ticket.receivingDepartmentId(), "HOD") != null;
                if (!admin && !hod) {
                    throw new SecurityException(
                            "Only an administrator or the receiving-department HoD can adjust SLA.");
                }
                slaDao.adjustDeadline(connection, ticketId, actor.getUserId(),
                        adjustmentSeconds, reason, Instant.now());
                connection.commit();
            } catch (SQLException | RuntimeException | WorkflowActionException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public SlaStatus ticketStatus(long ticketId) throws SQLException {
        try (Connection connection = connections.getConnection()) {
            return slaDao.loadTicketSla(connection, ticketId);
        }
    }

    public List<SlaDepartmentPerformance> departmentPerformance(SessionUser actor,
                                                                 AccessContext access)
            throws SQLException {
        if (actor == null || access == null) {
            throw new SecurityException("Authentication is required.");
        }
        if (!access.hasOrganizationRole("ADMIN")
                && access.departmentsForRole("HOD").isEmpty()) {
            throw new SecurityException("Only administrators and HoDs can view SLA performance.");
        }
        return slaDao.departmentPerformance();
    }

    public List<SlaPriorityPerformance> priorityPerformance(SessionUser actor,
                                                            AccessContext access)
            throws SQLException {
        requireAdminOrHod(actor, access);
        return slaDao.priorityPerformance();
    }

    public List<SlaMonthlyTrend> monthlyTrends(SessionUser actor,
                                               AccessContext access)
            throws SQLException {
        requireAdminOrHod(actor, access);
        return slaDao.monthlyTrends();
    }

    public void evaluateNotifications() throws SQLException {
        slaDao.evaluateNotifications();
    }

    public SlaEscalationPolicy escalationPolicy(SessionUser actor,AccessContext access)throws SQLException{
        requireAdmin(actor,access);return slaDao.escalationPolicy();
    }
    public void updateEscalationPolicy(SessionUser actor,AccessContext access,int warning,int critical,
                                       boolean notifyAdmins)throws SQLException{
        requireAdmin(actor,access);slaDao.saveEscalationPolicy(actor.getUserId(),warning,critical,notifyAdmins);
    }

    private static void requireAdmin(SessionUser actor, AccessContext access) {
        if (actor == null || access == null
                || !access.hasOrganizationRole("ADMIN")) {
            throw new SecurityException("Only an organization administrator can manage SLA policies.");
        }
    }

    private static void requireAdminOrHod(SessionUser actor, AccessContext access) {
        if (actor == null || access == null
                || (!access.hasOrganizationRole("ADMIN")
                && access.departmentsForRole("HOD").isEmpty())) {
            throw new SecurityException("Only administrators and HoDs can view SLA reports.");
        }
    }

    private static void rollback(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }
}
