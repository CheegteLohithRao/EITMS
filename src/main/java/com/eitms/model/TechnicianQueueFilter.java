package com.eitms.model;

import java.time.LocalDate;

public record TechnicianQueueFilter(String ticketReference, String status, String priority,
                                    LocalDate assignedDate, String assignmentState, Boolean overdue) {
    public String getTicketReference() {
        return ticketReference;
    }

    public String getStatus() {
        return status;
    }

    public String getPriority() {
        return priority;
    }

    public LocalDate getAssignedDate() {
        return assignedDate;
    }

    public String getAssignmentState() {
        return assignmentState;
    }

    public Boolean getOverdue() {
        return overdue;
    }

    public static TechnicianQueueFilter from(String ticketReference, String status, String priority,
                                              String assignedDate, String assignmentState,
                                              String overdue) {
        String reference = bounded(ticketReference, 40);
        String currentStatus = allowed(status, "ASSIGNED", "IN_PROGRESS", "ON_HOLD",
                "RESOLVED", "PENDING_VERIFICATION", "REOPENED");
        String currentPriority = allowed(priority, "P1", "P2", "P3", "P4");
        String currentAssignmentState = allowed(assignmentState, "NEW", "ACCEPTED");
        LocalDate date = null;
        if (assignedDate != null && !assignedDate.isBlank()) {
            try {
                date = LocalDate.parse(assignedDate.trim());
            } catch (RuntimeException exception) {
                throw new IllegalArgumentException("Assignment date must use YYYY-MM-DD format.", exception);
            }
        }
        Boolean isOverdue = null;
        if (overdue != null && !overdue.isBlank()) {
            if ("true".equalsIgnoreCase(overdue)) {
                isOverdue = true;
            } else if ("false".equalsIgnoreCase(overdue)) {
                isOverdue = false;
            } else {
                throw new IllegalArgumentException("Overdue filter is invalid.");
            }
        }
        return new TechnicianQueueFilter(reference, currentStatus, currentPriority,
                date, currentAssignmentState, isOverdue);
    }

    private static String bounded(String value, int maximumLength) {
        if (value == null) {
            return "";
        }
        String normalized = value.trim();
        if (normalized.length() > maximumLength) {
            throw new IllegalArgumentException("Ticket reference is too long.");
        }
        return normalized;
    }

    private static String allowed(String value, String... allowedValues) {
        if (value == null || value.isBlank()) {
            return "";
        }
        for (String allowed : allowedValues) {
            if (allowed.equals(value)) {
                return value;
            }
        }
        throw new IllegalArgumentException("A technician queue filter is invalid.");
    }
}
