package com.eitms.model;

public record TicketFilter(String search, String status, String priority) {
    public String getSearch() {
        return search;
    }

    public String getStatus() {
        return status;
    }

    public String getPriority() {
        return priority;
    }
    public static TicketFilter from(String search, String status, String priority) {
        return new TicketFilter(
                bounded(search, 100),
                allowed(status, "DRAFT", "SUBMITTED", "PENDING_HOD_APPROVAL", "APPROVED",
                        "REJECTED", "ASSIGNED", "IN_PROGRESS", "ON_HOLD", "RESOLVED",
                        "PENDING_VERIFICATION", "CLOSED", "REOPENED"),
                allowed(priority, "P1", "P2", "P3", "P4"));
    }

    private static String bounded(String value, int maximumLength) {
        if (value == null) {
            return "";
        }
        String normalized = value.trim();
        if (normalized.length() > maximumLength) {
            throw new IllegalArgumentException("Search text is too long.");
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
        throw new IllegalArgumentException("A ticket filter value is invalid.");
    }
}
