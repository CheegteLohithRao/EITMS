package com.eitms.service;

import com.eitms.security.AccessContext;
import com.eitms.security.RoleAssignment;
import com.eitms.security.SessionUser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HodApprovalServiceTest {
    @Test
    void blocksEmployeeAndOrganizationAdminFromApproving() {
        HodApprovalService service = new HodApprovalService(null, null);

        SessionUser employee = new SessionUser(102L, 10L, "Ops Employee", "ops.employee@eitms.example.invalid", "Ops");
        AccessContext employeeAccess = new AccessContext(
                List.of(new RoleAssignment(3L, "EMPLOYEE", "DEPARTMENT", 10L)), List.of());

        SessionUser admin = new SessionUser(1L, null, "Admin", "admin@eitms.example.invalid", null);
        AccessContext adminAccess = new AccessContext(
                List.of(new RoleAssignment(1L, "ADMIN", "ORGANIZATION", null)), List.of());

        assertThrows(SecurityException.class,
                () -> service.decide(employee, employeeAccess, 2004L, 7L, 2, "APPROVED", "ok"));
        assertThrows(SecurityException.class,
                () -> service.decide(admin, adminAccess, 2004L, 7L, 2, "APPROVED", "ok"));
    }

    @Test
    void blocksRejectionWithoutMandatoryReason() {
        HodApprovalService service = new HodApprovalService(null, null);
        SessionUser hod = new SessionUser(101L, 10L, "Ops HoD", "ops.hod@eitms.example.invalid", "Ops");
        AccessContext hodAccess = new AccessContext(
                List.of(new RoleAssignment(2L, "HOD", "DEPARTMENT", 10L)), List.of());

        WorkflowActionException blankEx = assertThrows(WorkflowActionException.class,
                () -> service.decide(hod, hodAccess, 2004L, 7L, 2, "REJECTED", "   "));
        assertTrue(blankEx.getMessage().contains("reason is required"));

        WorkflowActionException nullEx = assertThrows(WorkflowActionException.class,
                () -> service.decide(hod, hodAccess, 2004L, 7L, 2, "REJECTED", null));
        assertTrue(nullEx.getMessage().contains("reason is required"));
    }
}
