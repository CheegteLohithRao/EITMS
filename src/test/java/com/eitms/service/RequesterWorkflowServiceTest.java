package com.eitms.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RequesterWorkflowServiceTest {
    @Test
    void rejectionReasonIsMandatory() {
        WorkflowActionException exception = assertThrows(WorkflowActionException.class,
                () -> RequesterWorkflowService.requiredReason("  ",
                        "A rejection reason is required."));
        assertEquals("A rejection reason is required.", exception.getMessage());
    }

    @Test
    void rejectionReasonIsLengthLimited() {
        assertThrows(WorkflowActionException.class,
                () -> RequesterWorkflowService.requiredReason("x".repeat(2001),
                        "A rejection reason is required."));
    }

    @Test
    void reopeningReasonIsMandatory() {
        WorkflowActionException exception = assertThrows(WorkflowActionException.class,
                () -> RequesterWorkflowService.requiredReason(null,
                        "A reopening reason is required."));
        assertEquals("A reopening reason is required.", exception.getMessage());
    }

    @Test
    void nullActorCannotVerifyOrReopen() throws Exception {
        RequesterWorkflowService service = new RequesterWorkflowService(null, null, null);
        assertThrows(SecurityException.class,
                () -> service.accept(null, null, 1));
        assertThrows(SecurityException.class,
                () -> service.reopen(null, null, 1, "Issue recurred"));
    }
}
