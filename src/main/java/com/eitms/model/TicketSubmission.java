package com.eitms.model;

import java.util.Set;

public record TicketSubmission(
        String subject,
        String description,
        String justification,
        String impactSummary,
        long requestTypeId,
        long categoryId,
        String classificationCode,
        String priorityCode,
        long receivingDepartmentId,
        Set<Long> informationOwnerDepartmentIds) {

    public TicketSubmission {
        informationOwnerDepartmentIds = Set.copyOf(informationOwnerDepartmentIds);
    }
}
