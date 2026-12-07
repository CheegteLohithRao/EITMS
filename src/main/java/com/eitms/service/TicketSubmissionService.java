package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.TicketDao;
import com.eitms.model.TicketReference;
import com.eitms.model.TicketSubmission;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class TicketSubmissionService {
    private final DatabaseConnectionProvider connections;
    private final TicketDao tickets;

    public TicketSubmissionService(DatabaseConnectionProvider connections, TicketDao tickets) {
        this.connections = connections;
        this.tickets = tickets;
    }

    public String submit(SessionUser user, AccessContext access, TicketSubmission submission)
            throws SQLException, TicketSubmissionException {
        Map<String, String> errors = TicketSubmissionValidator.validate(submission);
        if (!errors.isEmpty()) {
            throw new TicketSubmissionException(errors);
        }
        Long requestingDepartmentId = user.getHomeDepartmentId();
        if (requestingDepartmentId == null || !access.canSubmitFor(requestingDepartmentId)) {
            throw new SecurityException("The active user is not authorized to submit for a department.");
        }

        if (submission.informationOwnerDepartmentIds().contains(requestingDepartmentId)) {
            throw new TicketSubmissionException(Map.of(
                    "informationOwnerDepartmentIds",
                    "The requesting department cannot also be an information-owning department."));
        }

        Instant submittedAt = Instant.now();
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                tickets.assertSubmitterEligible(connection, user.getUserId(), requestingDepartmentId);
                tickets.validateSubmissionReferences(connection, submission, requestingDepartmentId);

                TicketDao.ApprovalPolicy approvalPolicy = tickets.loadActiveApprovalPolicy(connection);
                TicketDao.SlaTarget slaTarget = tickets.loadActiveSlaTarget(
                        connection, submission.requestTypeId(), submission.priorityCode());
                TicketDao.DocumentRule documentRule = tickets.loadDocumentRule(
                        connection, submission.requestTypeId(), submission.classificationCode());

                long ticketId = tickets.insertTicket(
                        connection, user, submission, requestingDepartmentId, submittedAt);
                long revisionId = tickets.insertRevision(connection, ticketId, user, submission, submittedAt);
                Map<Long, Long> owners = tickets.insertOwners(
                        connection, ticketId, user, submission.informationOwnerDepartmentIds(), submittedAt);

                long approvalCycleId = tickets.insertApprovalCycle(
                        connection, ticketId, revisionId, approvalPolicy, submittedAt);
                createStages(connection, ticketId, approvalCycleId, requestingDepartmentId,
                        approvalPolicy, owners);
                tickets.insertSlaSnapshotAndDeadline(
                        connection, ticketId, user, submission, slaTarget, submittedAt);
                tickets.insertDocumentRequirement(connection, ticketId, documentRule, submittedAt);

                String ticketReference = TicketReference.fromId(
                        submittedAt.atZone(java.time.ZoneOffset.UTC).getYear(), ticketId);
                notifyApprovers(connection, ticketId, ticketReference, requestingDepartmentId,
                        submission.informationOwnerDepartmentIds(), submittedAt);
                tickets.insertHistory(connection, ticketId, user.getUserId(),
                        "SUBMITTED", "DRAFT", "SUBMITTED", submittedAt);
                tickets.insertHistory(connection, ticketId, user.getUserId(),
                        "APPROVAL_QUEUED", "SUBMITTED", "PENDING_HOD_APPROVAL", submittedAt);
                connection.commit();
                return ticketReference;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private void createStages(Connection connection, long ticketId, long cycleId,
                              long requestingDepartmentId, TicketDao.ApprovalPolicy policy,
                              Map<Long, Long> ownerParticipants) throws SQLException {
        int stageOrder = 1;
        boolean ownerStageConfigured = policy.stages().stream().anyMatch(stage ->
                "INFORMATION_OWNER_HOD".equals(stage.approverScope()) && stage.required());
        if (!ownerParticipants.isEmpty() && !ownerStageConfigured) {
            throw new SQLException("The active approval policy has no required information-owner stage.");
        }

        for (TicketDao.PolicyStage stage : policy.stages()) {
            if (!stage.required()) {
                continue;
            }
            if ("REQUESTING_HOD".equals(stage.approverScope())) {
                tickets.insertApprovalStage(
                        connection, cycleId, ticketId, stage.stageId(), null,
                        requestingDepartmentId, stage.stageCode(), stageOrder++, "REQUESTING_HOD");
            } else if ("INFORMATION_OWNER_HOD".equals(stage.approverScope())) {
                for (Map.Entry<Long, Long> owner : ownerParticipants.entrySet()) {
                    tickets.insertApprovalStage(
                            connection, cycleId, ticketId, stage.stageId(), owner.getValue(),
                            owner.getKey(), "OWNER_" + owner.getKey(), stageOrder++,
                            "INFORMATION_OWNER_HOD");
                }
            }
        }
    }

    private void notifyApprovers(Connection connection, long ticketId, String ticketReference,
                                 long requestingDepartmentId, Set<Long> ownerDepartmentIds,
                                 Instant submittedAt) throws SQLException {
        Set<Long> departments = new LinkedHashSet<>();
        departments.add(requestingDepartmentId);
        departments.addAll(ownerDepartmentIds);
        for (Long departmentId : departments) {
            long recipientId = tickets.activeDepartmentHead(connection, departmentId);
            String type = departmentId == requestingDepartmentId
                    ? "TICKET_SUBMITTED"
                    : "OWNER_APPROVAL_REQUIRED";
            String title = departmentId == requestingDepartmentId
                    ? "Ticket awaiting HoD review"
                    : "Information-owner approval required";
            tickets.insertNotification(connection, recipientId, ticketId, type, title,
                    "Ticket " + ticketReference + " requires review in your department.",
                    submittedAt);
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
