package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Set;

public final class HodApprovalService {
    private static final Set<String> ALLOWED_DECISIONS = Set.of("APPROVED", "REJECTED");
    private final DatabaseConnectionProvider connections;
    private final HodWorkflowDao dao;

    public HodApprovalService(DatabaseConnectionProvider connections, HodWorkflowDao dao) {
        this.connections = connections;
        this.dao = dao;
    }

    public String decide(SessionUser actor, AccessContext access, long ticketId, long stageId,
                         int expectedCycleNumber, String decision, String remarks)
            throws SQLException, WorkflowActionException {
        if (actor == null || access == null || access.departmentsForRole("HOD").isEmpty()) {
            throw new SecurityException("Only an authorized department HoD can record an approval decision.");
        }
        if (decision == null || !ALLOWED_DECISIONS.contains(decision)) {
            throw new WorkflowActionException("Unsupported approval decision.");
        }
        String normalizedRemarks = remarks == null ? "" : remarks.trim();
        if ("REJECTED".equals(decision) && normalizedRemarks.isEmpty()) {
            throw new WorkflowActionException("A rejection reason is required.");
        }
        if (normalizedRemarks.length() > 2000) {
            throw new WorkflowActionException("Remarks must be 2,000 characters or fewer.");
        }
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ApprovalDecisionOutcome outcome = decideInTransaction(
                        connection, actor, access, ticketId, stageId,
                        expectedCycleNumber, decision, remarks);
                connection.commit();
                return outcome.ticketStatus();
            } catch (SQLException | RuntimeException | WorkflowActionException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    public ApprovalDecisionOutcome decideInTransaction(Connection connection, SessionUser actor,
                                                         AccessContext access, long ticketId, long stageId,
                                                         int expectedCycleNumber, String decision,
                                                         String remarks)
            throws SQLException, WorkflowActionException {
        if (connection.getAutoCommit()) {
            throw new IllegalStateException("Approval decisions require an explicit transaction.");
        }
        if (actor == null || access == null || access.departmentsForRole("HOD").isEmpty()) {
            throw new SecurityException("Only an authorized department HoD can record an approval decision.");
        }
        if (decision == null || !ALLOWED_DECISIONS.contains(decision)) {
            throw new WorkflowActionException("Unsupported approval decision.");
        }
        String normalizedRemarks = remarks == null ? "" : remarks.trim();
        if ("REJECTED".equals(decision) && normalizedRemarks.isEmpty()) {
            throw new WorkflowActionException("A rejection reason is required.");
        }
        if (normalizedRemarks.length() > 2000) {
            throw new WorkflowActionException("Remarks must be 2,000 characters or fewer.");
        }

        Instant now = Instant.now();
        HodWorkflowDao.LockedTicket ticket = dao.lockTicket(connection, ticketId);
        if (ticket == null) {
            throw new WorkflowActionException("Ticket could not be found.");
        }
        HodWorkflowDao.LockedStage stage = dao.lockApprovalStage(connection, ticketId, stageId);
        if (stage == null) {
            throw new WorkflowActionException("Approval stage could not be found for this ticket.");
        }
        if (!access.hasRole("HOD", stage.departmentId())
                || !access.departmentsForRole("HOD").contains(stage.departmentId())) {
            throw new SecurityException("You are not authorized to decide approvals for this department.");
        }
        Long hodRoleAssignmentId = dao.findActiveDepartmentRoleAssignmentId(
                connection, actor.getUserId(), stage.departmentId(), "HOD");
        if (hodRoleAssignmentId == null) {
            throw new SecurityException("No active department HoD role assignment was found.");
        }

        if (!"PENDING_HOD_APPROVAL".equals(ticket.currentStatus())) {
            throw new WorkflowActionException("This ticket is no longer awaiting HoD approval.");
        }
        if (!"OPEN".equals(stage.cycleStatus()) || stage.cycleNumber() != expectedCycleNumber) {
            throw new WorkflowActionException("This approval cycle is no longer active.");
        }
        if (!"PENDING".equals(stage.stageStatus())) {
            throw new WorkflowActionException("This approval stage has already been decided.");
        }

        long decisionId = dao.insertApprovalDecision(connection, stageId, ticketId, actor.getUserId(),
                hodRoleAssignmentId, decision, normalizedRemarks, now);
        dao.updateStageStatus(connection, stageId, decision);

        String newTicketStatus;
        String historyEvent;
        if ("REJECTED".equals(decision)) {
            newTicketStatus = "REJECTED";
            historyEvent = "HOD_REJECTED";
            dao.closeApprovalCycle(connection, stage.approvalCycleId(), "REJECTED", now);
            dao.updateTicketStatus(connection, ticketId, newTicketStatus, now);
            dao.insertNotification(connection, ticket.requesterUserId(), ticketId,
                    "TICKET_REJECTED", "Ticket rejected",
                    "Ticket " + ticket.ticketNumber() + " was rejected: " + normalizedRemarks, now);
        } else {
            int remaining = dao.countPendingStages(connection, stage.approvalCycleId());
            if (remaining == 0) {
                newTicketStatus = "APPROVED";
                historyEvent = "HOD_APPROVED";
                dao.closeApprovalCycle(connection, stage.approvalCycleId(), "APPROVED", now);
                dao.updateTicketStatus(connection, ticketId, newTicketStatus, now);
                dao.insertNotification(connection, ticket.requesterUserId(), ticketId,
                        "TICKET_APPROVED", "Ticket approved",
                        "Ticket " + ticket.ticketNumber() + " has been approved and is ready for department assignment.", now);
            } else {
                newTicketStatus = "PENDING_HOD_APPROVAL";
                historyEvent = "APPROVAL_STAGE_APPROVED";
                dao.insertNotification(connection, ticket.requesterUserId(), ticketId,
                        "TICKET_APPROVAL_STAGE_APPROVED", "Approval stage completed",
                        "Ticket " + ticket.ticketNumber()
                                + " passed an approval stage and is awaiting any remaining department approvals.", now);
            }
        }

        dao.insertStatusHistory(connection, ticketId, actor.getUserId(), historyEvent,
                ticket.currentStatus(), newTicketStatus, normalizedRemarks, now);
        dao.insertAuditEvent(connection, actor.getUserId(),
                "REJECTED".equals(decision) ? "TICKET_APPROVAL_REJECTED" : "TICKET_APPROVAL_APPROVED",
                "TICKET", ticketId, ticket.currentStatus(), newTicketStatus, normalizedRemarks, now);

        return new ApprovalDecisionOutcome(newTicketStatus, decisionId);
    }

    private static void rollback(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }
}
