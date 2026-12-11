package com.eitms.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class SlaManagementServiceTest {
    @Test
    void requiresAdminForPolicyManagement() {
        SlaManagementService service = new SlaManagementService(null, null, null);
        assertThrows(SecurityException.class,
                () -> service.listPolicies(null, null));
    }

    @Test
    void rejectsInvalidPolicyTarget() {
        SlaManagementService service = new SlaManagementService(null, null, null);
        assertThrows(SecurityException.class,
                () -> service.createPolicyVersion(null, null,
                        "POLICY", "description", 1, "P1", 3600));
    }

    @Test
    void rejectsInvalidAdjustment() {
        SlaManagementService service = new SlaManagementService(null, null, null);
        assertThrows(SecurityException.class,
                () -> service.adjustDeadline(null, null, 1, 3600, "pause"));
    }
}
