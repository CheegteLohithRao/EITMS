package com.eitms.model;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public record ApprovalQueueFilter(
        String ticketNumber,
        String requester,
        String priority,
        String status,
        long requestTypeId,
        String submittedDate) {

    public String getTicketNumber() {
        return ticketNumber;
    }

    public String getRequester() {
        return requester;
    }

    public String getPriority() {
        return priority;
    }

    public String getStatus() {
        return status;
    }

    public long getRequestTypeId() {
        return requestTypeId;
    }

    public String getSubmittedDate() {
        return submittedDate;
    }

    public static ApprovalQueueFilter from(String ticketNumber, String requester,
                                           String priority, String status,
                                           String requestTypeId, String submittedDate) {
        return new ApprovalQueueFilter(
                bounded(ticketNumber, 40),
                bounded(requester, 100),
                allowed(priority, "P1", "P2", "P3", "P4"),
                allowed(status, "PENDING", "APPROVED", "REJECTED"),
                parseOptionalPositiveLong(requestTypeId),
                parseOptionalDate(submittedDate));
    }

    private static String bounded(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLen) {
            throw new IllegalArgumentException("Filter value is too long.");
        }
        return trimmed;
    }

    private static String allowed(String value, String... allowedValues) {
        if (value == null || value.isBlank()) {
            return "";
        }
        for (String candidate : allowedValues) {
            if (candidate.equals(value)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unsupported approval filter value.");
    }

    private static long parseOptionalPositiveLong(String value) {
        if (value == null || value.isBlank()) {
            return 0L;
        }
        try {
            long parsed = Long.parseLong(value.trim());
            if (parsed <= 0) {
                throw new IllegalArgumentException("Request type filter must be positive.");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid request type filter.", exception);
        }
    }

    private static String parseOptionalDate(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String trimmed = value.trim();
        try {
            LocalDate.parse(trimmed);
            return trimmed;
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Invalid submission date filter.", exception);
        }
    }
}
