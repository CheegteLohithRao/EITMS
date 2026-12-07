package com.eitms.service;

import com.eitms.model.TicketSubmission;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketSubmissionValidatorTest {
    @Test
    void rejectsReceivingDepartmentAsInformationOwner() {
        TicketSubmission submission = new TicketSubmission(
                "Equipment access", "Please provide access.", null, null,
                1, 1, "ROUTINE", "P3", 5, Set.of(5L));

        assertTrue(TicketSubmissionValidator.validate(submission)
                .containsKey("informationOwnerDepartmentIds"));
    }

    @Test
    void acceptsValidRequestWithoutOwnerDepartments() {
        TicketSubmission submission = new TicketSubmission(
                "Equipment access", "Please provide access.", null, null,
                1, 1, "ROUTINE", "P3", 5, Set.of());

        assertTrue(TicketSubmissionValidator.validate(submission).isEmpty());
    }
}
