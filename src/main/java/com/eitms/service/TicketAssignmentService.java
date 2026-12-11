package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;

public final class TicketAssignmentService {
    private final DatabaseConnectionProvider connections;
    private final HodWorkflowDao dao;

    public TicketAssignmentService(DatabaseConnectionProvider connections, HodWorkflowDao dao) {
        this.connections = connections;
        this.dao = dao;
    }

    public void assign(SessionUser actor, AccessContext access, long ticketId,
                       long assigneeUserId, String reason)
            throws SQLException, WorkflowActionException {
        if (actor == null || access == null || access.departmentsForRole("HOD").isEmpty()) {
            throw new SecurityException("Only an authorized department HoD can assign tickets.");
        }
        if (assigneeUserId <= 0) {
            throw new WorkflowActionException("Choose an eligible assignee.");
        }
        String normalizedReason = reason == null ? "" : reason.trim();
        if (normalizedReason.length() > 1000) {
            throw new WorkflowActionException("Assignment remarks must be 1,000 characters or fewer.");
        }

        Instant now = Instant.now();
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                HodWorkflowDao.LockedTicket ticket = dao.lockTicket(connection, ticketId);
                if (ticket == null) {
                    throw new WorkflowActionException("Ticket could not be found.");
                }
                if (!access.departmentsForRole("HOD").contains(ticket.receivingDepartmentId())) {
                    throw new SecurityException("You are not authorized to assign tickets for this receiving department.");
                }
                Long assignerRoleAssignmentId = dao.findActiveDepartmentRoleAssignmentId(
                        connection, actor.getUserId(), ticket.receivingDepartmentId(), "HOD");
                if (assignerRoleAssignmentId == null) {
                    throw new SecurityException("No active department HoD role assignment was found.");
                }
                if (!"APPROVED".equals(ticket.currentStatus())
                        && !"REOPENED".equals(ticket.currentStatus())) {
                    throw new WorkflowActionException(
                            "Only approved or reopened tickets can be assigned.");
                }
                if (dao.hasActiveAssignment(connection, ticketId)) {
                    throw new WorkflowActionException("This ticket already has an active assignment.");
                }
                if (!dao.isPhysicalGateSatisfied(connection, ticketId)) {
                    throw new WorkflowActionException(
                            "Physical documentation gate is pending; assignment is blocked until required signatures are recorded.");
                }

                Long assigneeRoleAssignmentId = dao.findActiveDepartmentRoleAssignmentId(
                        connection, assigneeUserId, ticket.receivingDepartmentId(), "TECHNICIAN", "EMPLOYEE");
                if (assigneeRoleAssignmentId == null) {
                    throw new WorkflowActionException(
                            "The selected user is not active or does not hold an eligible role in the receiving department.");
                }

                dao.insertAssignment(connection, ticketId, ticket.receivingDepartmentId(),
                        assigneeUserId, assigneeRoleAssignmentId,
                        actor.getUserId(), assignerRoleAssignmentId, now, normalizedReason);
                dao.updateTicketStatus(connection, ticketId, "ASSIGNED", now);
                dao.insertStatusHistory(connection, ticketId, actor.getUserId(),
                        "TICKET_ASSIGNED", ticket.currentStatus(), "ASSIGNED", normalizedReason, now);
                dao.insertAuditEvent(connection, actor.getUserId(), "TICKET_ASSIGNED",
                        "TICKET", ticketId, ticket.currentStatus(), "ASSIGNED", normalizedReason, now);

                dao.insertNotification(connection, assigneeUserId, ticketId,
                        "TICKET_ASSIGNED", "Ticket assigned to you",
                        "Ticket " + ticket.ticketNumber() + " has been assigned to you.", now);
                if (ticket.requesterUserId() != assigneeUserId) {
                    dao.insertNotification(connection, ticket.requesterUserId(), ticketId,
                            "TICKET_ASSIGNED", "Ticket assigned",
                            "Ticket " + ticket.ticketNumber() + " has been assigned for processing.", now);
                }

                connection.commit();
            } catch (SQLException | RuntimeException | WorkflowActionException exception) {
                rollback(connection, exception);
                throw exception;
            }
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
