package com.eitms.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccessContextTest {
    @Test
    void departmentScopedAssignmentsAndGrantsDoNotLeakAcrossDepartments() {
        AccessContext access = new AccessContext(
                List.of(new RoleAssignment(12, "EMPLOYEE", "DEPARTMENT", 10L)),
                List.of(new PermissionGrant("PROCESS_TICKET", "DEPARTMENT", 20L)));

        assertTrue(access.canSubmitFor(10L));
        assertFalse(access.canSubmitFor(20L));
        assertFalse(access.hasOrganizationRole("EMPLOYEE"));
        assertTrue(access.hasPermission("PROCESS_TICKET", 20L));
        assertFalse(access.hasPermission("PROCESS_TICKET", 10L));
    }

    @Test
    void organizationScopedAssignmentAppliesWithoutChangingDepartmentRoleChecks() {
        AccessContext access = new AccessContext(
                List.of(new RoleAssignment(7, "ADMIN", "ORGANIZATION", null)),
                List.of());

        assertTrue(access.hasOrganizationRole("ADMIN"));
        assertTrue(access.hasRole("ADMIN", 20L));
        assertFalse(access.canSubmitFor(20L));
    }
}
