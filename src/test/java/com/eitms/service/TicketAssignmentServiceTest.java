package com.eitms.service;

import com.eitms.security.AccessContext;
import com.eitms.security.RoleAssignment;
import com.eitms.security.SessionUser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketAssignmentServiceTest {
    @Test
    void blocksEmployeeAndOrganizationAdminFromAssigning() {
        TicketAssignmentService service = new TicketAssignmentService(null, null);

        SessionUser employee = new SessionUser(102L, 10L, "Ops Employee", "ops.employee@eitms.example.invalid", "Ops");
        AccessContext employeeAccess = new AccessContext(
                List.of(new RoleAssignment(3L, "EMPLOYEE", "DEPARTMENT", 10L)), List.of());

        SessionUser admin = new SessionUser(1L, null, "Admin", "admin@eitms.example.invalid", null);
        AccessContext adminAccess = new AccessContext(
                List.of(new RoleAssignment(1L, "ADMIN", "ORGANIZATION", null)), List.of());

        assertThrows(SecurityException.class,
                () -> service.assign(employee, employeeAccess, 2008L, 103L, "assign"));
        assertThrows(SecurityException.class,
                () -> service.assign(admin, adminAccess, 2008L, 103L, "assign"));
    }

    @Test
    void blocksMissingAssigneeSelection() {
        TicketAssignmentService service = new TicketAssignmentService(null, null);
        SessionUser hod = new SessionUser(101L, 10L, "Ops HoD", "ops.hod@eitms.example.invalid", "Ops");
        AccessContext hodAccess = new AccessContext(
                List.of(new RoleAssignment(2L, "HOD", "DEPARTMENT", 10L)), List.of());

        WorkflowActionException ex = assertThrows(WorkflowActionException.class,
                () -> service.assign(hod, hodAccess, 2008L, 0L, ""));
        assertTrue(ex.getMessage().contains("eligible assignee"));
    }
}
