package com.eitms.service;

import com.eitms.model.TicketSubmission;
import com.eitms.security.AccessContext;
import com.eitms.security.RoleAssignment;
import com.eitms.security.SessionUser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketSubmissionServiceTest {
    @Test
    void rejectsRequestingDepartmentAsInformationOwnerWithFieldError() {
        TicketSubmissionService service = new TicketSubmissionService(null, null);
        SessionUser employee = new SessionUser(
                102L, 10L, "Operations Employee", "ops.employee@eitms.example.invalid", "Operations");
        AccessContext access = new AccessContext(
                List.of(new RoleAssignment(3L, "EMPLOYEE", "DEPARTMENT", 10L)),
                List.of());
        TicketSubmission submission = new TicketSubmission(
                "Need VPN access",
                "Please enable VPN access for operations reporting.",
                "",
                "",
                3L,
                1L,
                "ROUTINE",
                "P3",
                30L,
                Set.of(10L));

        TicketSubmissionException exception = assertThrows(
                TicketSubmissionException.class,
                () -> service.submit(employee, access, submission));
        assertTrue(exception.getFieldErrors().containsKey("informationOwnerDepartmentIds"));
        assertEquals(
                "The requesting department cannot also be an information-owning department.",
                exception.getFieldErrors().get("informationOwnerDepartmentIds"));
    }

    @Test
    void rejectsUserWithoutEmployeeRoleForHomeDepartment() {
        TicketSubmissionService service = new TicketSubmissionService(null, null);
        SessionUser hod = new SessionUser(
                101L, 10L, "Operations HoD", "ops.hod@eitms.example.invalid", "Operations");
        AccessContext access = new AccessContext(
                List.of(new RoleAssignment(2L, "HOD", "DEPARTMENT", 10L)),
                List.of());
        TicketSubmission submission = new TicketSubmission(
                "Need VPN access",
                "Please enable VPN access for operations reporting.",
                "",
                "",
                3L,
                1L,
                "ROUTINE",
                "P3",
                30L,
                Set.of());

        assertThrows(SecurityException.class, () -> service.submit(hod, access, submission));
    }
}
