package com.eitms.model;

import java.sql.Timestamp;

public final class ApprovalQueueItem {
    private final long ticketId;
    private final String ticketNumber;
    private final String subject;
    private final String requesterName;
    private final String requestType;
    private final String categoryName;
    private final String classification;
    private final String priority;
    private final Timestamp submittedAt;
    private final String currentStatus;
    private final boolean physicalDocumentRequired;
    private final String physicalGateStatus;
    private final long stageId;
    private final String stageCode;
    private final String stageStatus;
    private final int cycleNumber;
    private final long departmentId;
    private final String cycleStatus;

    public ApprovalQueueItem(long ticketId, String ticketNumber, String subject, String requesterName,
                             String requestType, String categoryName, String classification, String priority,
                             Timestamp submittedAt, String currentStatus, boolean physicalDocumentRequired,
                             String physicalGateStatus, long stageId, String stageCode, String stageStatus,
                             int cycleNumber, long departmentId, String cycleStatus) {
        this.ticketId = ticketId;
        this.ticketNumber = ticketNumber;
        this.subject = subject;
        this.requesterName = requesterName;
        this.requestType = requestType;
        this.categoryName = categoryName;
        this.classification = classification;
        this.priority = priority;
        this.submittedAt = submittedAt;
        this.currentStatus = currentStatus;
        this.physicalDocumentRequired = physicalDocumentRequired;
        this.physicalGateStatus = physicalGateStatus;
        this.stageId = stageId;
        this.stageCode = stageCode;
        this.stageStatus = stageStatus;
        this.cycleNumber = cycleNumber;
        this.departmentId = departmentId;
        this.cycleStatus = cycleStatus;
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

    public String getRequesterName() {
        return requesterName;
    }

    public String getRequestType() {
        return requestType;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getClassification() {
        return classification;
    }

    public String getPriority() {
        return priority;
    }

    public Timestamp getSubmittedAt() {
        return submittedAt;
    }

    public String getCurrentStatus() {
        return currentStatus;
    }

    public boolean isPhysicalDocumentRequired() {
        return physicalDocumentRequired;
    }

    public String getPhysicalGateStatus() {
        return physicalGateStatus;
    }

    public long getStageId() {
        return stageId;
    }

    public String getStageCode() {
        return stageCode;
    }

    public String getStageStatus() {
        return stageStatus;
    }

    public int getCycleNumber() {
        return cycleNumber;
    }

    public long getDepartmentId() {
        return departmentId;
    }

    public String getCycleStatus() {
        return cycleStatus;
    }
}
