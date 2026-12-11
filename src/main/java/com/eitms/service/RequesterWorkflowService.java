package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.RequesterWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;

public final class RequesterWorkflowService {
    private final DatabaseConnectionProvider connections;
    private final HodWorkflowDao hodDao;
    private final RequesterWorkflowDao requesterDao;

    public RequesterWorkflowService(DatabaseConnectionProvider connections,
                                    HodWorkflowDao hodDao,
                                    RequesterWorkflowDao requesterDao) {
        this.connections = connections;
        this.hodDao = hodDao;
        this.requesterDao = requesterDao;
    }

    public void acceptResolution(SessionUser actor, AccessContext access, long ticketId)
            throws SQLException, WorkflowActionException {
        executeVerification(actor, access, ticketId, "ACCEPT", null);
    }

    public void accept(SessionUser actor, AccessContext access, long ticketId)
            throws SQLException, WorkflowActionException {
        acceptResolution(actor, access, ticketId);
    }

    public void rejectResolution(SessionUser actor, AccessContext access, long ticketId, String reason)
            throws SQLException, WorkflowActionException {
        String normalized = requiredReason(reason,
                "A rejection reason is required.");
        executeVerification(actor, access, ticketId, "REJECT", normalized);
    }

    public void reject(SessionUser actor, AccessContext access, long ticketId, String reason)
            throws SQLException, WorkflowActionException {
        rejectResolution(actor, access, ticketId, reason);
    }

    public void reopen(SessionUser actor, AccessContext access, long ticketId, String reason)
            throws SQLException, WorkflowActionException {
        String normalized = requiredReason(reason,
                "A reopening reason is required.");
        if (actor == null || access == null) {
            throw new SecurityException("Authentication is required to reopen a ticket.");
        }
        if (ticketId <= 0) {
            throw new WorkflowActionException("Ticket reference is invalid.");
        }

        Instant now = Instant.now();
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                HodWorkflowDao.LockedTicket ticket = hodDao.lockTicket(connection, ticketId);
                if (ticket == null) {
                    throw new WorkflowActionException("Ticket could not be found.");
                }
                if (!"CLOSED".equals(ticket.currentStatus())) {
                    throw new WorkflowActionException("Only closed tickets can be reopened.");
                }

                boolean requester = requesterDao.isRequester(connection, ticketId, actor.getUserId());
                boolean organizationAdmin = access.hasOrganizationRole("ADMIN");
                boolean authorizedHod = access.departmentsForRole("HOD").contains(
                        ticket.requestingDepartmentId())
                        || access.departmentsForRole("HOD").contains(ticket.receivingDepartmentId());
                if (authorizedHod) {
                    Long hodRoleId = hodDao.findActiveDepartmentRoleAssignmentId(
                            connection, actor.getUserId(),
                            access.departmentsForRole("HOD").contains(ticket.receivingDepartmentId())
                                    ? ticket.receivingDepartmentId()
                                    : ticket.requestingDepartmentId(),
                            "HOD");
                    authorizedHod = hodRoleId != null;
                }
                if (!requester && !organizationAdmin && !authorizedHod) {
                    throw new SecurityException("Only the requester, an authorized HoD, or an administrator can reopen this ticket.");
                }

                hodDao.updateTicketStatus(connection, ticketId, "REOPENED", now);
                hodDao.insertStatusHistory(connection, ticketId, actor.getUserId(),
                        "TICKET_REOPENED", "CLOSED", "REOPENED", normalized, now);
                hodDao.insertAuditEvent(connection, actor.getUserId(), "TICKET_REOPENED",
                        "TICKET", ticketId, "CLOSED", "REOPENED", normalized, now);

                RequesterWorkflowDao.ActiveAssignment assignment =
                        requesterDao.findActiveAssignment(connection, ticketId);
                if (assignment != null) {
                    hodDao.insertNotification(connection, assignment.assigneeUserId(), ticketId,
                            "TICKET_REOPENED", "Ticket reopened",
                            "Ticket " + ticket.ticketNumber() + " was reopened: " + normalized, now);
                }
                hodDao.insertNotification(connection, ticket.requesterUserId(), ticketId,
                        "TICKET_REOPENED", "Ticket reopened",
                        "Ticket " + ticket.ticketNumber() + " was reopened: " + normalized, now);

                connection.commit();
            } catch (SQLException | RuntimeException | WorkflowActionException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private void executeVerification(SessionUser actor, AccessContext access, long ticketId,
                                     String decision, String reason)
            throws SQLException, WorkflowActionException {
        if (actor == null || access == null) {
            throw new SecurityException("Authentication is required to verify a ticket.");
        }
        if (ticketId <= 0) {
            throw new WorkflowActionException("Ticket reference is invalid.");
        }

        Instant now = Instant.now();
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                HodWorkflowDao.LockedTicket ticket = hodDao.lockTicket(connection, ticketId);
                if (ticket == null) {
                    throw new WorkflowActionException("Ticket could not be found.");
                }
                if (!requesterDao.isRequester(connection, ticketId, actor.getUserId())) {
                    throw new SecurityException("Only the ticket requester can verify this resolution.");
                }
                if (!access.canSubmitFor(ticket.requestingDepartmentId())
                        && !access.hasOrganizationRole("ADMIN")) {
                    throw new SecurityException("The requester is not authorized to verify this ticket.");
                }
                if (!"PENDING_VERIFICATION".equals(ticket.currentStatus())) {
                    throw new WorkflowActionException("This ticket is not awaiting requester verification.");
                }

                RequesterWorkflowDao.LockedResolution resolution =
                        requesterDao.lockLatestPendingResolution(connection, ticketId);
                if (resolution == null || !"PENDING".equals(resolution.verificationStatus())) {
                    throw new WorkflowActionException("The resolution has already been verified.");
                }

                if ("ACCEPT".equals(decision)) {
                    requesterDao.verifyResolution(connection, resolution.resolutionId(),
                            actor.getUserId(), "VERIFIED", null, now);
                    hodDao.updateTicketStatus(connection, ticketId, "CLOSED", now);
                    hodDao.insertStatusHistory(connection, ticketId, actor.getUserId(),
                            "REQUESTER_VERIFIED", "PENDING_VERIFICATION", "CLOSED",
                            "Requester accepted the resolution.", now);
                    hodDao.insertAuditEvent(connection, actor.getUserId(), "REQUESTER_VERIFIED",
                            "TICKET", ticketId, "PENDING_VERIFICATION", "CLOSED",
                            "Requester accepted the resolution.", now);
                    RequesterWorkflowDao.ActiveAssignment assignment =
                            requesterDao.findActiveAssignment(connection, ticketId);
                    if (assignment != null) {
                        hodDao.insertNotification(connection, assignment.assigneeUserId(), ticketId,
                                "TICKET_CLOSED", "Ticket closed",
                                "Ticket " + ticket.ticketNumber()
                                        + " was accepted and closed by the requester.", now);
                    }
                } else {
                    requesterDao.verifyResolution(connection, resolution.resolutionId(),
                            actor.getUserId(), "RETURNED", reason, now);
                    hodDao.updateTicketStatus(connection, ticketId, "IN_PROGRESS", now);
                    hodDao.insertStatusHistory(connection, ticketId, actor.getUserId(),
                            "REQUESTER_REJECTED_RESOLUTION", "PENDING_VERIFICATION", "IN_PROGRESS",
                            reason, now);
                    hodDao.insertAuditEvent(connection, actor.getUserId(),
                            "REQUESTER_REJECTED_RESOLUTION", "TICKET", ticketId,
                            "PENDING_VERIFICATION", "IN_PROGRESS", reason, now);

                    RequesterWorkflowDao.ActiveAssignment assignment =
                            requesterDao.findActiveAssignment(connection, ticketId);
                    if (assignment != null) {
                        hodDao.insertNotification(connection, assignment.assigneeUserId(), ticketId,
                                "TICKET_RESOLUTION_RETURNED", "Resolution returned",
                                "Ticket " + ticket.ticketNumber()
                                        + " was returned for further work: " + reason, now);
                    }
                    Long hodId = hodDao.findActiveDepartmentHead(connection,
                            ticket.receivingDepartmentId());
                    if (hodId != null) {
                        hodDao.insertNotification(connection, hodId, ticketId,
                                "TICKET_RESOLUTION_RETURNED", "Resolution returned",
                                "Ticket " + ticket.ticketNumber()
                                        + " was rejected by the requester: " + reason, now);
                    }
                }

                connection.commit();
            } catch (SQLException | RuntimeException | WorkflowActionException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public static String requiredReason(String reason, String requiredMessage)
            throws WorkflowActionException {
        if (reason == null || reason.trim().isEmpty()) {
            throw new WorkflowActionException(requiredMessage);
        }
        String normalized = reason.trim();
        if (normalized.length() > 2000) {
            throw new WorkflowActionException("The explanation must be 2,000 characters or fewer.");
        }
        return normalized;
    }

    private static void rollback(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }
}
