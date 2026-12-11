package com.eitms.service;

import com.eitms.dao.HodWorkflowDao.BatchItemSnapshot;
import com.eitms.security.AccessContext;
import com.eitms.security.RoleAssignment;
import com.eitms.security.SessionUser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HodBulkApprovalServiceTest {
    private static final SessionUser HOD =
            new SessionUser(101L, 10L, "Ops HoD", "ops.hod@eitms.example.invalid", "Operations");
    private static final AccessContext HOD_ACCESS = new AccessContext(
            List.of(new RoleAssignment(2L, "HOD", "DEPARTMENT", 10L)), List.of());

    @Test
    void acceptsValidApprovalAndRejectionRequests() {
        assertDoesNotThrow(() -> HodBulkApprovalService.validateRequest(
                HOD, HOD_ACCESS, List.of(new HodBulkApprovalService.DecisionItem(2001, 21, 1)),
                "APPROVED", ""));
        assertDoesNotThrow(() -> HodBulkApprovalService.validateRequest(
                HOD, HOD_ACCESS, List.of(new HodBulkApprovalService.DecisionItem(2001, 21, 1)),
                "REJECTED", "Not approved because required details are missing."));
    }

    @Test
    void rejectsEmptySelectionDuplicateTicketsAndBatchesAboveTheLimit() {
        WorkflowActionException empty = assertThrows(WorkflowActionException.class,
                () -> HodBulkApprovalService.validateRequest(HOD, HOD_ACCESS, List.of(), "APPROVED", ""));
        assertTrue(empty.getMessage().contains("at least one"));

        WorkflowActionException duplicate = assertThrows(WorkflowActionException.class,
                () -> HodBulkApprovalService.validateRequest(HOD, HOD_ACCESS,
                        List.of(new HodBulkApprovalService.DecisionItem(2001, 21, 1),
                                new HodBulkApprovalService.DecisionItem(2001, 22, 1)),
                        "APPROVED", ""));
        assertTrue(duplicate.getMessage().contains("only be selected once"));

        List<HodBulkApprovalService.DecisionItem> oversized = IntStream.rangeClosed(1, 51)
                .mapToObj(ticketId -> new HodBulkApprovalService.DecisionItem(ticketId, ticketId + 100, 1))
                .toList();
        WorkflowActionException tooMany = assertThrows(WorkflowActionException.class,
                () -> HodBulkApprovalService.validateRequest(HOD, HOD_ACCESS, oversized, "APPROVED", ""));
        assertTrue(tooMany.getMessage().contains("at most 50"));
    }

    @Test
    void rejectsMissingRejectionReasonAndInvalidIdentifiers() {
        WorkflowActionException missingReason = assertThrows(WorkflowActionException.class,
                () -> HodBulkApprovalService.validateRequest(HOD, HOD_ACCESS,
                        List.of(new HodBulkApprovalService.DecisionItem(2001, 21, 1)),
                        "REJECTED", "  "));
        assertTrue(missingReason.getMessage().contains("rejection reason"));

        assertThrows(WorkflowActionException.class,
                () -> HodBulkApprovalService.validateRequest(HOD, HOD_ACCESS,
                        List.of(new HodBulkApprovalService.DecisionItem(0, 21, 1)),
                        "APPROVED", ""));
    }

    @Test
    void rejectsEmployeesAndAdminsWithoutDepartmentHodAuthority() {
        SessionUser employee = new SessionUser(102L, 10L, "Employee", "employee@example.invalid", "Operations");
        AccessContext employeeAccess = new AccessContext(
                List.of(new RoleAssignment(3L, "EMPLOYEE", "DEPARTMENT", 10L)), List.of());
        SessionUser admin = new SessionUser(1L, null, "Admin", "admin@example.invalid", null);
        AccessContext adminAccess = new AccessContext(
                List.of(new RoleAssignment(1L, "ADMIN", "ORGANIZATION", null)), List.of());
        List<HodBulkApprovalService.DecisionItem> selection =
                List.of(new HodBulkApprovalService.DecisionItem(2001, 21, 1));

        assertThrows(SecurityException.class,
                () -> HodBulkApprovalService.validateRequest(employee, employeeAccess, selection, "APPROVED", ""));
        assertThrows(SecurityException.class,
                () -> HodBulkApprovalService.validateRequest(admin, adminAccess, selection, "APPROVED", ""));
    }

    @Test
    void enforcesDepartmentScopeAndIndependentlyClassifiesStaleItems() {
        assertTrue(HodBulkApprovalService.isAuthorizedDepartment(HOD_ACCESS, 10L));
        assertFalse(HodBulkApprovalService.isAuthorizedDepartment(HOD_ACCESS, 20L));

        BatchItemSnapshot current = snapshot("PENDING_HOD_APPROVAL", "OPEN", "PENDING", 3);
        assertTrue(HodBulkApprovalService.isEligible(current, 3));
        assertFalse(HodBulkApprovalService.isEligible(current, 2));
        assertFalse(HodBulkApprovalService.isEligible(
                snapshot("APPROVED", "CLOSED", "APPROVED", 3), 3));
        assertFalse(HodBulkApprovalService.isEligible(
                snapshot("PENDING_HOD_APPROVAL", "OPEN", "APPROVED", 3), 3));
    }

    @Test
    void aggregatesCompletePartialAndFailedBatchOutcomes() {
        assertEquals("COMPLETED", HodBulkApprovalService.batchStatus(2, 2));
        assertEquals("PARTIAL", HodBulkApprovalService.batchStatus(1, 2));
        assertEquals("FAILED", HodBulkApprovalService.batchStatus(0, 2));
    }

    private static BatchItemSnapshot snapshot(String ticketStatus, String cycleStatus,
                                              String stageStatus, int cycleNumber) {
        return new BatchItemSnapshot(2001L, "EITMS-2001", ticketStatus, null, "P2",
                3001L, 4001L, 10L, stageStatus, cycleNumber, cycleStatus);
    }
}
