package com.eitms.service;

import com.eitms.model.TicketSubmission;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class TicketSubmissionValidator {
    private static final Set<String> CLASSIFICATIONS = Set.of("ROUTINE", "MAJOR", "CRITICAL");
    private static final Set<String> PRIORITIES = Set.of("P1", "P2", "P3", "P4");

    private TicketSubmissionValidator() {
    }

    public static Map<String, String> validate(TicketSubmission submission) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (submission.subject() == null || submission.subject().isBlank()) {
            errors.put("subject", "Enter a subject.");
        } else if (submission.subject().length() > 200) {
            errors.put("subject", "Subject must be 200 characters or fewer.");
        }
        if (submission.description() == null || submission.description().isBlank()) {
            errors.put("description", "Describe the request.");
        } else if (submission.description().length() > 20000) {
            errors.put("description", "Description must be 20,000 characters or fewer.");
        }
        if (length(submission.justification()) > 20000) {
            errors.put("justification", "Justification must be 20,000 characters or fewer.");
        }
        if (length(submission.impactSummary()) > 20000) {
            errors.put("impactSummary", "Impact summary must be 20,000 characters or fewer.");
        }
        if (submission.requestTypeId() <= 0) {
            errors.put("requestTypeId", "Choose a request type.");
        }
        if (submission.categoryId() <= 0) {
            errors.put("categoryId", "Choose a category.");
        }
        if (submission.classificationCode() == null
                || !CLASSIFICATIONS.contains(submission.classificationCode())) {
            errors.put("classificationCode", "Choose a valid classification.");
        }
        if (submission.priorityCode() == null || !PRIORITIES.contains(submission.priorityCode())) {
            errors.put("priorityCode", "Choose a valid priority.");
        }
        if (submission.receivingDepartmentId() <= 0) {
            errors.put("receivingDepartmentId", "Choose a receiving department.");
        }
        if (submission.informationOwnerDepartmentIds().contains(submission.receivingDepartmentId())) {
            errors.put("informationOwnerDepartmentIds",
                    "The receiving department cannot also be an information-owning department.");
        }
        return Map.copyOf(errors);
    }

    private static int length(String value) {
        return value == null ? 0 : value.length();
    }
}
