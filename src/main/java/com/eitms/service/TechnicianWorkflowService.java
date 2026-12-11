package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.PriorityInterruptionDao;
import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class TechnicianWorkflowService {
    private static final int MAX_WORK_LOG_LENGTH = 2000;
    private final DatabaseConnectionProvider connections;
    private final HodWorkflowDao hodDao;
    private final TechnicianWorkflowDao technicianDao;
    private final PriorityInterruptionDao interruptionDao;

    public TechnicianWorkflowService(DatabaseConnectionProvider connections,
                                     HodWorkflowDao hodDao,
                                     TechnicianWorkflowDao technicianDao) {
        this.connections = connections;
        this.hodDao = hodDao;
        this.technicianDao = technicianDao;
        this.interruptionDao = new PriorityInterruptionDao(connections);
    }

    public void accept(SessionUser actor, AccessContext access, long ticketId, long assignmentId)
            throws SQLException, WorkflowActionException {
        execute(actor, access, ticketId, assignmentId, (connection, ticket, assignment, now) -> {
            requireStatus(ticket.currentStatus(), "ASSIGNED", "Only a newly assigned ticket can be accepted.");
            if (technicianDao.isAccepted(connection, ticketId, assignmentId)) {
                throw new WorkflowActionException("This assignment has already been accepted.");
            }
            writeEvent(connection, actor, ticketId, assignmentId, "TECHNICIAN_ASSIGNMENT_ACCEPTED",
                    "ASSIGNED", "ASSIGNED", "Assignment accepted.", null, now);
            technicianDao.updateTicketStatus(connection, ticketId, "ASSIGNED", now);
            notifyUsers(connection, List.of(ticket.requesterUserId(), assignment.assignedByUserId()),
                    actor.getUserId(), ticketId, "TICKET_ASSIGNMENT_ACCEPTED",
                    "Assignment accepted", "The assigned technician has acknowledged ticket "
                            + ticket.ticketNumber() + ".", now);
            return null;
        });
    }

    public void startWork(SessionUser actor, AccessContext access, long ticketId, long assignmentId)
            throws SQLException, WorkflowActionException {
        execute(actor, access, ticketId, assignmentId, (connection, ticket, assignment, now) -> {
            if (!"ASSIGNED".equals(ticket.currentStatus())
                    && !"REOPENED".equals(ticket.currentStatus())) {
                throw new WorkflowActionException(
                        "Only an assigned or reopened ticket can be started.");
            }
            if (!technicianDao.isAccepted(connection, ticketId, assignmentId)) {
                throw new WorkflowActionException("Accept this assignment before starting work.");
            }
            if (!hodDao.isPhysicalGateSatisfied(connection, ticketId)) {
                throw new WorkflowActionException(
                        "Work is blocked until the required physical documentation gate is satisfied.");
            }
            technicianDao.ensureResponsibility(connection, ticketId, assignmentId,
                    actor.getUserId(), now);
            technicianDao.updateTicketStatus(connection, ticketId, "IN_PROGRESS", now);
            writeEvent(connection, actor, ticketId, assignmentId, "TECHNICIAN_WORK_STARTED",
                    ticket.currentStatus(), "IN_PROGRESS", "Technician started work.", null, now);
            notifyRequester(connection, actor.getUserId(), ticketId, ticket.requesterUserId(),
                    "TICKET_WORK_STARTED", "Work started",
                    "Work has started on ticket " + ticket.ticketNumber() + ".", now);
            return null;
        });
    }

    public void addWorkLog(SessionUser actor, AccessContext access, long ticketId, long assignmentId,
                           String workPerformed, String findings, String actionsTaken,
                           String progressUpdate, Integer durationMinutes)
            throws SQLException, WorkflowActionException {
        String workSummary = composeWorkSummary(workPerformed, findings, actionsTaken, progressUpdate);
        if (durationMinutes != null && (durationMinutes < 1 || durationMinutes > 1440)) {
            throw new WorkflowActionException("Time spent must be between 1 and 1,440 minutes.");
        }
        execute(actor, access, ticketId, assignmentId, (connection, ticket, assignment, now) -> {
            requireStatus(ticket.currentStatus(), "IN_PROGRESS",
                    "Work logs can only be added while the ticket is in progress.");
            long responsibilityId = technicianDao.ensureResponsibility(connection, ticketId,
                    assignmentId, actor.getUserId(), now);
            Instant startedAt = durationMinutes == null
                    ? now
                    : now.minusSeconds(durationMinutes.longValue() * 60L);
            long workLogId = technicianDao.insertWorkLog(connection, ticketId, responsibilityId,
                    actor.getUserId(), workSummary, startedAt, now, now);
            writeEvent(connection, actor, ticketId, assignmentId, "TECHNICIAN_WORK_LOGGED",
                    "IN_PROGRESS", "IN_PROGRESS", "Technician recorded a work update.",
                    workLogId, now);
            notifyRequesterAndHod(connection, actor.getUserId(), ticket, assignment,
                    "TICKET_PROGRESS_UPDATE", "Technician progress update",
                    "New progress was recorded for ticket " + ticket.ticketNumber() + ".", now);
            return null;
        });
    }

    public void placeOnHold(SessionUser actor, AccessContext access, long ticketId,
                            long assignmentId, String reason)
            throws SQLException, WorkflowActionException {
        String normalized = requiredText(reason, 2000, "A reason is required to place a ticket on hold.");
        execute(actor, access, ticketId, assignmentId, (connection, ticket, assignment, now) -> {
            requireStatus(ticket.currentStatus(), "IN_PROGRESS",
                    "Only an in-progress ticket can be placed on hold.");
            if (technicianDao.hasOpenHoldInterval(connection, ticketId)) {
                throw new WorkflowActionException("This ticket already has an open hold interval.");
            }
            technicianDao.insertHoldInterval(connection, ticketId, normalized, now);
            technicianDao.updateTicketStatus(connection, ticketId, "ON_HOLD", now);
            writeEvent(connection, actor, ticketId, assignmentId, "TECHNICIAN_ON_HOLD",
                    "IN_PROGRESS", "ON_HOLD", normalized, null, now);
            notifyRequesterAndHod(connection, actor.getUserId(), ticket, assignment,
                    "TICKET_ON_HOLD", "Ticket placed on hold",
                    "Ticket " + ticket.ticketNumber() + " was placed on hold: " + normalized, now);
            return null;
        });
    }

    public void resumeWork(SessionUser actor, AccessContext access, long ticketId,
                           long assignmentId, String remark)
            throws SQLException, WorkflowActionException {
        String normalized = requiredText(remark, 2000, "A resumption remark is required.");
        execute(actor, access, ticketId, assignmentId, (connection, ticket, assignment, now) -> {
            requireStatus(ticket.currentStatus(), "ON_HOLD", "Only an on-hold ticket can be resumed.");
            if(interruptionDao.hasActiveInterruption(connection,ticketId,actor.getUserId()))
                throw new WorkflowActionException("This ticket is paused by a priority interruption. Use the interruption resume action after the higher priority ticket is resolved.");
            technicianDao.closeHoldInterval(connection, ticketId, normalized, now);
            technicianDao.updateTicketStatus(connection, ticketId, "IN_PROGRESS", now);
            writeEvent(connection, actor, ticketId, assignmentId, "TECHNICIAN_WORK_RESUMED",
                    "ON_HOLD", "IN_PROGRESS", normalized, null, now);
            notifyRequesterAndHod(connection, actor.getUserId(), ticket, assignment,
                    "TICKET_WORK_RESUMED", "Work resumed",
                    "Work has resumed on ticket " + ticket.ticketNumber() + ".", now);
            return null;
        });
    }

    public void resolve(SessionUser actor, AccessContext access, long ticketId, long assignmentId,
                        String summary, String detailedNotes)
            throws SQLException, WorkflowActionException {
        String normalizedSummary = requiredText(summary, 2000,
                "A resolution summary is required.");
        String normalizedNotes = requiredText(detailedNotes, 10000,
                "Detailed resolution notes are required.");
        String resolution = "Summary:\n" + normalizedSummary + "\n\nDetailed resolution notes:\n"
                + normalizedNotes;
        execute(actor, access, ticketId, assignmentId, (connection, ticket, assignment, now) -> {
            requireStatus(ticket.currentStatus(), "IN_PROGRESS",
                    "Only an in-progress ticket can be submitted as resolved.");
            long resolutionId = technicianDao.insertResolution(connection, ticketId, assignmentId,
                    actor.getUserId(), resolution, now);
            technicianDao.updateTicketStatus(connection, ticketId, "PENDING_VERIFICATION", now);
            writeEvent(connection, actor, ticketId, assignmentId, "TECHNICIAN_RESOLVED",
                    "IN_PROGRESS", "PENDING_VERIFICATION", "Resolution submitted for verification.",
                    resolutionId, now);
            interruptionDao.recordHigherTicketResolved(connection,ticketId,actor.getUserId(),now);
            notifyRequesterAndHod(connection, actor.getUserId(), ticket, assignment,
                    "TICKET_RESOLVED", "Resolution submitted",
                    "Ticket " + ticket.ticketNumber()
                            + " has been resolved and is awaiting verification.", now);
            return null;
        });
    }

    static String composeWorkSummary(String workPerformed, String findings, String actionsTaken,
                                     String progressUpdate) throws WorkflowActionException {
        String work = requiredText(workPerformed, 1000, "Describe the work performed.");
        StringBuilder summary = new StringBuilder("Work performed:\n").append(work);
        appendSection(summary, "Investigation findings", findings, 1000);
        appendSection(summary, "Actions taken", actionsTaken, 1000);
        appendSection(summary, "Progress update", progressUpdate, 1000);
        if (summary.length() > MAX_WORK_LOG_LENGTH) {
            throw new WorkflowActionException("The combined work log must be 2,000 characters or fewer.");
        }
        return summary.toString();
    }

    private static void appendSection(StringBuilder summary, String title, String value, int maximumLength)
            throws WorkflowActionException {
        if (value == null || value.isBlank()) {
            return;
        }
        String normalized = value.trim();
        if (normalized.length() > maximumLength) {
            throw new WorkflowActionException(title + " must be " + maximumLength + " characters or fewer.");
        }
        summary.append("\n\n").append(title).append(":\n").append(normalized);
    }

    private static String requiredText(String value, int maximumLength, String requiredMessage)
            throws WorkflowActionException {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty()) {
            throw new WorkflowActionException(requiredMessage);
        }
        if (normalized.length() > maximumLength) {
            throw new WorkflowActionException("Text must be " + maximumLength + " characters or fewer.");
        }
        return normalized;
    }

    private <T> T execute(SessionUser actor, AccessContext access, long ticketId, long assignmentId,
                          WorkflowAction<T> action)
            throws SQLException, WorkflowActionException {
        requireTechnician(actor, access);
        if (ticketId <= 0 || assignmentId <= 0) {
            throw new WorkflowActionException("Ticket or assignment reference is invalid.");
        }
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                HodWorkflowDao.LockedTicket ticket = hodDao.lockTicket(connection, ticketId);
                if (ticket == null) {
                    throw new WorkflowActionException("Ticket could not be found.");
                }
                TechnicianWorkflowDao.LockedAssignment assignment =
                        technicianDao.lockCurrentAssignment(connection, ticketId, assignmentId);
                if (assignment == null) {
                    throw new WorkflowActionException("The assignment is no longer active for this ticket.");
                }
                if (assignment.assigneeUserId() != actor.getUserId()) {
                    throw new SecurityException("Only the currently assigned technician can perform this action.");
                }
                if (!access.hasRole("TECHNICIAN", assignment.departmentId())
                        || hodDao.findActiveDepartmentRoleAssignmentId(connection, actor.getUserId(),
                        assignment.departmentId(), "TECHNICIAN") == null) {
                    throw new SecurityException("No active technician role is assigned in this department.");
                }
                T result = action.execute(connection, ticket, assignment, Instant.now());
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException | WorkflowActionException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private static void requireTechnician(SessionUser actor, AccessContext access) {
        if (actor == null || access == null || access.departmentsForRole("TECHNICIAN").isEmpty()) {
            throw new SecurityException("Only an authorized department technician can perform this action.");
        }
    }

    private static void requireStatus(String actual, String expected, String message)
            throws WorkflowActionException {
        if (!expected.equals(actual)) {
            throw new WorkflowActionException(message);
        }
    }

    private void writeEvent(Connection connection, SessionUser actor, long ticketId, long assignmentId,
                            String eventCode, String previousStatus, String newStatus, String reason,
                            Long detailId, Instant happenedAt) throws SQLException {
        technicianDao.insertHistory(connection, ticketId, actor.getUserId(), eventCode,
                previousStatus, newStatus, reason, assignmentId, detailId, happenedAt);
        technicianDao.insertAudit(connection, actor.getUserId(), ticketId, eventCode,
                previousStatus, newStatus, reason, assignmentId, happenedAt);
    }

    private void notifyRequester(Connection connection, long actorId, long ticketId,
                                 long requesterId, String type, String title, String message,
                                 Instant happenedAt) throws SQLException {
        notifyUsers(connection, Set.of(requesterId), actorId, ticketId, type, title, message, happenedAt);
    }

    private void notifyRequesterAndHod(Connection connection, long actorId,
                                       HodWorkflowDao.LockedTicket ticket,
                                       TechnicianWorkflowDao.LockedAssignment assignment,
                                       String type, String title, String message, Instant happenedAt)
            throws SQLException, WorkflowActionException {
        Long hodId = technicianDao.findActiveDepartmentHead(connection, assignment.departmentId());
        if (hodId == null) {
            throw new WorkflowActionException(
                    "No active HoD is configured for this receiving department; the action was not saved.");
        }
        notifyUsers(connection, List.of(ticket.requesterUserId(), hodId), actorId,
                ticket.ticketId(), type, title, message, happenedAt);
    }

    private void notifyUsers(Connection connection, Iterable<Long> recipients, long actorId, long ticketId,
                             String type, String title, String message, Instant happenedAt)
            throws SQLException {
        Set<Long> uniqueRecipients = new LinkedHashSet<>();
        recipients.forEach(uniqueRecipients::add);
        for (Long recipientId : uniqueRecipients) {
            if (recipientId != actorId) {
                technicianDao.insertNotification(connection, recipientId, ticketId,
                        type, title, message, happenedAt);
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

    @FunctionalInterface
    private interface WorkflowAction<T> {
        T execute(Connection connection, HodWorkflowDao.LockedTicket ticket,
                  TechnicianWorkflowDao.LockedAssignment assignment, Instant now)
                throws SQLException, WorkflowActionException;
    }
}
