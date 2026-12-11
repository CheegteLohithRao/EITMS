package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.HodWorkflowDao.BatchItemSnapshot;
import com.eitms.model.ApprovalBulkItemResult;
import com.eitms.model.ApprovalBulkResult;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class HodBulkApprovalService {
    public static final int MAX_BATCH_SIZE = 50;
    private static final Logger LOGGER = Logger.getLogger(HodBulkApprovalService.class.getName());

    private final DatabaseConnectionProvider connections;
    private final HodWorkflowDao dao;
    private final HodApprovalService approvalService;

    public HodBulkApprovalService(DatabaseConnectionProvider connections, HodWorkflowDao dao,
                                  HodApprovalService approvalService) {
        this.connections = connections;
        this.dao = dao;
        this.approvalService = approvalService;
    }

    public ApprovalBulkResult decide(SessionUser actor, AccessContext access, List<DecisionItem> selection,
                                     String decision, String remarks, String returnUrl)
            throws WorkflowActionException {
        validateRequest(actor, access, selection, decision, remarks);
        String normalizedRemarks = remarks == null ? "" : remarks.trim();
        List<ApprovalBulkItemResult> outcomes = new ArrayList<>(
                java.util.Collections.nCopies(selection.size(), null));
        Map<Long, List<PreparedItem>> byDepartment = new LinkedHashMap<>();

        for (int index = 0; index < selection.size(); index++) {
            DecisionItem item = selection.get(index);
            try {
                BatchItemSnapshot snapshot = dao.findBatchItemSnapshot(item.ticketId(), item.stageId());
                if (snapshot == null) {
                    outcomes.set(index, skipped("Ticket unavailable", "The selected approval item could not be found."));
                    continue;
                }
                if (!isAuthorizedDepartment(access, snapshot.departmentId())) {
                    outcomes.set(index, skipped("Ticket unavailable",
                            "You are not authorized to decide approvals for this department."));
                    continue;
                }
                if (!hasActiveHodRole(actor.getUserId(), snapshot.departmentId())) {
                    outcomes.set(index, skipped(snapshot.ticketNumber(),
                            "Your active HoD authority for this department could not be confirmed."));
                    continue;
                }
                boolean eligible = isEligible(snapshot, item.expectedCycleNumber());
                String staleReason = eligible ? null : ineligibleReason(snapshot, item.expectedCycleNumber());
                byDepartment.computeIfAbsent(snapshot.departmentId(), ignored -> new ArrayList<>())
                        .add(new PreparedItem(index, item, snapshot, eligible, staleReason, access));
            } catch (SQLException exception) {
                LOGGER.log(Level.SEVERE, "Unable to validate a selected approval batch item.", exception);
                outcomes.set(index, failure("Ticket unavailable",
                        "The approval item could not be checked because the database is temporarily unavailable."));
            }
        }

        List<Long> batchIds = new ArrayList<>();
        for (Map.Entry<Long, List<PreparedItem>> entry : byDepartment.entrySet()) {
            processDepartmentBatch(actor, entry.getKey(), entry.getValue(), normalizedRemarks,
                    decision, outcomes, batchIds);
        }

        long succeeded = outcomes.stream().filter(ApprovalBulkItemResult::isSuccess).count();
        String auditWarning = recordBatchAudit(actor, decision, selection.size(), (int) succeeded,
                batchIds, normalizedRemarks);
        List<ApprovalBulkItemResult> completed = outcomes.stream()
                .map(item -> item == null
                        ? failure("Ticket unavailable", "No result was recorded for this selection.")
                        : item)
                .toList();
        return new ApprovalBulkResult(decision, completed, batchIds, auditWarning, returnUrl);
    }

    public static void validateRequest(SessionUser actor, AccessContext access,
                                       List<DecisionItem> selection, String decision, String remarks)
            throws WorkflowActionException {
        if (actor == null || access == null || access.departmentsForRole("HOD").isEmpty()) {
            throw new SecurityException("Only an authorized department HoD can record bulk decisions.");
        }
        if (selection == null || selection.isEmpty()) {
            throw new WorkflowActionException("Select at least one pending approval.");
        }
        if (selection.size() > MAX_BATCH_SIZE) {
            throw new WorkflowActionException("A bulk decision can contain at most 50 tickets.");
        }
        Set<Long> selectedTicketIds = new HashSet<>();
        for (DecisionItem item : selection) {
            if (item == null || item.ticketId() <= 0 || item.stageId() <= 0 || item.expectedCycleNumber() <= 0) {
                throw new WorkflowActionException("The selected approval item contains an invalid identifier.");
            }
            if (!selectedTicketIds.add(item.ticketId())) {
                throw new WorkflowActionException("A ticket may only be selected once per bulk decision.");
            }
        }
        if (!"APPROVED".equals(decision) && !"REJECTED".equals(decision)) {
            throw new WorkflowActionException("Unsupported bulk approval decision.");
        }
        String normalizedRemarks = remarks == null ? "" : remarks.trim();
        if ("REJECTED".equals(decision) && normalizedRemarks.isEmpty()) {
            throw new WorkflowActionException("A rejection reason is required for every selected ticket.");
        }
        if (normalizedRemarks.length() > 2000) {
            throw new WorkflowActionException("Remarks must be 2,000 characters or fewer.");
        }
    }

    private boolean hasActiveHodRole(long userId, long departmentId) throws SQLException {
        try (Connection connection = connections.getConnection()) {
            return dao.findActiveDepartmentRoleAssignmentId(connection, userId, departmentId, "HOD") != null;
        }
    }

    private void processDepartmentBatch(SessionUser actor, long departmentId, List<PreparedItem> items,
                                        String remarks, String decision,
                                        List<ApprovalBulkItemResult> outcomes, List<Long> batchIds) {
        long batchId;
        Map<Integer, Long> batchItemIds = new LinkedHashMap<>();
        Instant selectedAt = Instant.now();
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                batchId = dao.createApprovalBatch(connection, actor.getUserId(), departmentId, remarks, selectedAt);
                for (PreparedItem item : items) {
                    String previewResult = item.eligible() ? "ELIGIBLE"
                            : (item.snapshot().cycleNumber() != item.request().expectedCycleNumber()
                                || !"OPEN".equals(item.snapshot().cycleStatus()) ? "STALE" : "INELIGIBLE");
                    String itemOutcome = item.eligible() ? "PENDING" : "SKIPPED";
                    Instant processedAt = item.eligible() ? null : selectedAt;
                    long batchItemId = dao.insertApprovalBatchItem(
                            connection, batchId, item.snapshot(), previewResult, item.staleReason(),
                            itemOutcome, selectedAt, processedAt);
                    if (item.eligible()) {
                        batchItemIds.put(item.index(), batchItemId);
                    } else {
                        outcomes.set(item.index(), skipped(item.snapshot().ticketNumber(), item.staleReason()));
                    }
                }
                connection.commit();
                batchIds.add(batchId);
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to create the approval batch; no ticket decision was applied.", exception);
            for (PreparedItem item : items) {
                outcomes.set(item.index(), failure(item.snapshot().ticketNumber(),
                        "The batch could not be recorded; no decision was applied."));
            }
            return;
        }

        for (PreparedItem item : items) {
            Long batchItemId = batchItemIds.get(item.index());
            if (batchItemId == null) {
                continue;
            }
            outcomes.set(item.index(), processItem(actor, item, batchItemId, decision, remarks));
        }

        long succeeded = items.stream()
                .map(item -> outcomes.get(item.index()))
                .filter(ApprovalBulkItemResult::isSuccess)
                .count();
        String batchStatus = batchStatus((int) succeeded, items.size());
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                dao.finishApprovalBatch(connection, batchId, batchStatus, Instant.now());
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to finalize an approval batch.", exception);
        }
    }

    private ApprovalBulkItemResult processItem(SessionUser actor, PreparedItem item, long batchItemId,
                                               String decision, String remarks) {
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ApprovalDecisionOutcome outcome = approvalService.decideInTransaction(
                        connection, actor, item.access(), item.request().ticketId(),
                        item.request().stageId(), item.request().expectedCycleNumber(), decision, remarks);
                dao.completeApprovalBatchItem(connection, batchItemId, outcome.decisionId(), Instant.now());
                connection.commit();
                return new ApprovalBulkItemResult(item.snapshot().ticketNumber(), decision,
                        "Decision recorded successfully.");
            } catch (SQLException | RuntimeException | WorkflowActionException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (WorkflowActionException exception) {
            return failedResult(batchItemId, "SKIPPED", item.snapshot().ticketNumber(), exception.getMessage());
        } catch (SecurityException exception) {
            return failedResult(batchItemId, "SKIPPED", item.snapshot().ticketNumber(),
                    "Department authorization changed before processing.");
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Bulk approval decision failed and was rolled back.", exception);
            return failedResult(batchItemId, "FAILED", item.snapshot().ticketNumber(),
                    "The decision could not be saved; its transaction was rolled back.");
        }
    }

    private ApprovalBulkItemResult failedResult(long batchItemId, String status,
                                                String ticketReference, String reason) {
        if (persistFailure(batchItemId, status, reason)) {
            return "SKIPPED".equals(status)
                    ? skipped(ticketReference, reason) : failure(ticketReference, reason);
        }
        String message = reason + " The failure outcome could not be recorded in the batch.";
        return "SKIPPED".equals(status)
                ? skipped(ticketReference, message) : failure(ticketReference, message);
    }

    private boolean persistFailure(long batchItemId, String status, String reason) {
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                dao.failApprovalBatchItem(connection, batchItemId, status, reason, Instant.now());
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to persist the approval batch item failure.", exception);
            return false;
        }
    }

    private String recordBatchAudit(SessionUser actor, String decision, int selected, int succeeded,
                                    List<Long> batchIds, String remarks) {
        int failed = selected - succeeded;
        String batchIdList = batchIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        String aggregateRemarks = "Batch IDs: " + batchIdList + ". " + (remarks == null ? "" : remarks);
        if (aggregateRemarks.length() > 2000) {
            aggregateRemarks = aggregateRemarks.substring(0, 2000);
        }
        try (Connection connection = connections.getConnection()) {
            connection.setAutoCommit(false);
            try {
                dao.insertBulkAuditEvent(connection, actor.getUserId(), decision,
                        selected, succeeded, failed, batchIdList, aggregateRemarks, Instant.now());
                connection.commit();
                return null;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to record the aggregate approval batch audit event.", exception);
            return "The ticket outcomes were processed, but the batch audit summary could not be saved.";
        }
    }

    private static String ineligibleReason(BatchItemSnapshot snapshot, int expectedCycleNumber) {
        if (!snapshot.cycleStatus().equals("OPEN") || snapshot.cycleNumber() != expectedCycleNumber) {
            return "The approval cycle changed or is no longer open.";
        }
        if (!snapshot.ticketStatus().equals("PENDING_HOD_APPROVAL")) {
            return "The ticket is no longer awaiting HoD approval.";
        }
        return "The approval stage has already been decided.";
    }

    static boolean isAuthorizedDepartment(AccessContext access, long departmentId) {
        return access != null && access.hasRole("HOD", departmentId)
                && access.departmentsForRole("HOD").contains(departmentId);
    }

    static boolean isEligible(BatchItemSnapshot snapshot, int expectedCycleNumber) {
        return snapshot.ticketStatus().equals("PENDING_HOD_APPROVAL")
                && snapshot.cycleStatus().equals("OPEN")
                && snapshot.stageStatus().equals("PENDING")
                && snapshot.cycleNumber() == expectedCycleNumber;
    }

    static String batchStatus(int succeeded, int total) {
        if (total < 1 || succeeded < 0 || succeeded > total) {
            throw new IllegalArgumentException("Invalid approval batch outcome counts.");
        }
        return succeeded == total ? "COMPLETED" : (succeeded == 0 ? "FAILED" : "PARTIAL");
    }

    private static ApprovalBulkItemResult failure(String reference, String message) {
        return new ApprovalBulkItemResult(reference, "FAILED", message);
    }

    private static ApprovalBulkItemResult skipped(String reference, String message) {
        return new ApprovalBulkItemResult(reference, "SKIPPED", message);
    }

    private static void rollback(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }

    public record DecisionItem(long ticketId, long stageId, int expectedCycleNumber) {
    }

    private record PreparedItem(int index, DecisionItem request, BatchItemSnapshot snapshot,
                                boolean eligible, String staleReason, AccessContext access) {
    }
}
