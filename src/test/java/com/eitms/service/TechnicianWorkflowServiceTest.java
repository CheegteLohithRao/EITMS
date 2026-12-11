package com.eitms.service;

import com.eitms.security.AccessContext;
import com.eitms.security.RoleAssignment;
import com.eitms.security.SessionUser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TechnicianWorkflowServiceTest {
    private final TechnicianWorkflowService service =
            new TechnicianWorkflowService(null, null, null);
    private final SessionUser technician =
            new SessionUser(103L, 10L, "Technician", "ops.tech@eitms.example.invalid", "Operations");
    private final AccessContext technicianAccess =
            new AccessContext(List.of(new RoleAssignment(4L, "TECHNICIAN", "DEPARTMENT", 10L)), List.of());

    @Test
    void employeeCannotUseTechnicianActions() {
        SessionUser employee =
                new SessionUser(102L, 10L, "Employee", "ops.employee@eitms.example.invalid", "Operations");
        AccessContext employeeAccess =
                new AccessContext(List.of(new RoleAssignment(3L, "EMPLOYEE", "DEPARTMENT", 10L)), List.of());

        assertThrows(SecurityException.class,
                () -> service.accept(employee, employeeAccess, 2008L, 1L));
        assertThrows(SecurityException.class,
                () -> service.startWork(employee, employeeAccess, 2008L, 1L));
    }

    @Test
    void holdAndResumeRequireReasonsBeforeDatabaseAccess() {
        WorkflowActionException hold = assertThrows(WorkflowActionException.class,
                () -> service.placeOnHold(technician, technicianAccess, 2008L, 1L, "  "));
        WorkflowActionException resume = assertThrows(WorkflowActionException.class,
                () -> service.resumeWork(technician, technicianAccess, 2008L, 1L, null));

        assertTrue(hold.getMessage().contains("reason"));
        assertTrue(resume.getMessage().contains("remark"));
    }

    @Test
    void resolutionRequiresBothSummaryAndDetailedNotes() {
        WorkflowActionException missingSummary = assertThrows(WorkflowActionException.class,
                () -> service.resolve(technician, technicianAccess, 2008L, 1L, "", "Details"));
        WorkflowActionException missingNotes = assertThrows(WorkflowActionException.class,
                () -> service.resolve(technician, technicianAccess, 2008L, 1L, "Summary", " "));

        assertTrue(missingSummary.getMessage().contains("summary"));
        assertTrue(missingNotes.getMessage().contains("notes"));
    }

    @Test
    void workLogRequiresWorkAndBoundsRecordedTime() {
        assertThrows(WorkflowActionException.class,
                () -> service.addWorkLog(technician, technicianAccess, 2008L, 1L,
                        " ", null, null, null, null));
        assertThrows(WorkflowActionException.class,
                () -> service.addWorkLog(technician, technicianAccess, 2008L, 1L,
                        "Work", null, null, null, 1441));
    }

    @Test
    void workLogStoresStructuredUpdatesInChronologicalText() throws Exception {
        String summary = TechnicianWorkflowService.composeWorkSummary(
                "Inspected service", "Found a configuration mismatch",
                "Corrected the setting", "Monitoring the service");

        assertTrue(summary.indexOf("Work performed:") < summary.indexOf("Investigation findings:"));
        assertTrue(summary.indexOf("Investigation findings:") < summary.indexOf("Actions taken:"));
        assertTrue(summary.indexOf("Actions taken:") < summary.indexOf("Progress update:"));
        assertEquals(4, summary.split("\n\n").length);
    }
}
