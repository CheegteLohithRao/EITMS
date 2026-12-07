package com.eitms.model;

import java.sql.Timestamp;

public final class TicketSummary {
    private final long ticketId;
    private final String ticketNumber;
    private final String subject;
    private final String status;
    private final String priority;
    private final String classification;
    private final String requestType;
    private final String requestingDepartment;
    private final String receivingDepartment;
    private final Timestamp updatedAt;
    private final String approvalStage;
    private final boolean physicalDocumentRequired;
    private final String physicalGateStatus;

    public TicketSummary(long ticketId, String ticketNumber, String subject, String status,
                         String priority, String classification, String requestType,
                         String requestingDepartment, String receivingDepartment,
                         Timestamp updatedAt, String approvalStage,
                         boolean physicalDocumentRequired, String physicalGateStatus) {
        this.ticketId = ticketId;
        this.ticketNumber = ticketNumber;
        this.subject = subject;
        this.status = status;
        this.priority = priority;
        this.classification = classification;
        this.requestType = requestType;
        this.requestingDepartment = requestingDepartment;
        this.receivingDepartment = receivingDepartment;
        this.updatedAt = updatedAt;
        this.approvalStage = approvalStage;
        this.physicalDocumentRequired = physicalDocumentRequired;
        this.physicalGateStatus = physicalGateStatus;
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

    public String getStatus() {
        return status;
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

    public String getRequestingDepartment() {
        return requestingDepartment;
    }

    public String getReceivingDepartment() {
        return receivingDepartment;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public String getApprovalStage() {
        return approvalStage;
    }

    public boolean isPhysicalDocumentRequired() {
        return physicalDocumentRequired;
    }

    public String getPhysicalGateStatus() {
        return physicalGateStatus;
    }
}
