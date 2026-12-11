package com.eitms.model;

import java.sql.Timestamp;

public final class TechnicianQueueItem {
    private final long ticketId;
    private final String ticketNumber;
    private final String subject;
    private final String requestingDepartment;
    private final String priority;
    private final String classification;
    private final String requestType;
    private final Timestamp assignedAt;
    private final String status;
    private final Timestamp slaDeadline;
    private final Long secondsRemaining;
    private final boolean accepted;

    public TechnicianQueueItem(long ticketId, String ticketNumber, String subject,
                               String requestingDepartment, String priority, String classification,
                               String requestType, Timestamp assignedAt, String status,
                               Timestamp slaDeadline, Long secondsRemaining, boolean accepted) {
        this.ticketId = ticketId;
        this.ticketNumber = ticketNumber;
        this.subject = subject;
        this.requestingDepartment = requestingDepartment;
        this.priority = priority;
        this.classification = classification;
        this.requestType = requestType;
        this.assignedAt = assignedAt;
        this.status = status;
        this.slaDeadline = slaDeadline;
        this.secondsRemaining = secondsRemaining;
        this.accepted = accepted;
    }

    public long getTicketId() {
        return ticketId;
    }

    public String getTicketNumber() {
        return ticketNumber;
    }

    public String getSubject() {
        return subject;
    }

    public String getRequestingDepartment() {
        return requestingDepartment;
    }

    public String getPriority() {
        return priority;
    }

    public String getClassification() {
        return classification;
    }

    public String getRequestType() {
        return requestType;
    }

    public Timestamp getAssignedAt() {
        return assignedAt;
    }

    public String getStatus() {
        return status;
    }

    public Timestamp getSlaDeadline() {
        return slaDeadline;
    }

    public Long getSecondsRemaining() {
        return secondsRemaining;
    }

    public boolean isAccepted() {
        return accepted;
    }

    public boolean isOverdue() {
        return secondsRemaining != null && secondsRemaining < 0;
    }

    public String getSlaTimeLabel() {
        if (secondsRemaining == null) {
            return "No SLA deadline";
        }
        long seconds = Math.abs(secondsRemaining);
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        String duration = days > 0
                ? days + "d " + hours + "h"
                : hours > 0 ? hours + "h " + minutes + "m" : minutes + "m";
        return isOverdue() ? "Overdue by " + duration : duration + " remaining";
    }
}
