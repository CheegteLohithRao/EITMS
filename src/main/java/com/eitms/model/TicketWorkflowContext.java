package com.eitms.model;

import java.sql.Timestamp;

public final class TicketWorkflowContext {
    private final long receivingDepartmentId;
    private final String categoryName;
    private final int currentRevisionNumber;
    private final Timestamp submittedAt;
    private final Integer slaTargetSeconds;
    private final Timestamp slaBaseDeadline;
    private final Timestamp slaEffectiveDeadline;
    private final int requiredHodSignatures;
    private final int recordedPhysicalSignatures;
    private final Integer currentCycleNumber;
    private final String currentCycleStatus;
    private final Long pendingStageId;
    private final String pendingStageCode;
    private final String pendingStageType;
    private final String pendingStageDepartmentName;
    private final String currentAssigneeName;
    private final String assignedByName;
    private final Timestamp assignedAt;
    private final String assignmentReason;

    public TicketWorkflowContext(long receivingDepartmentId, String categoryName, int currentRevisionNumber,
                                 Timestamp submittedAt, Integer slaTargetSeconds, Timestamp slaBaseDeadline,
                                 Timestamp slaEffectiveDeadline, int requiredHodSignatures,
                                 int recordedPhysicalSignatures, Integer currentCycleNumber,
                                 String currentCycleStatus, Long pendingStageId, String pendingStageCode,
                                 String pendingStageType, String pendingStageDepartmentName,
                                 String currentAssigneeName, String assignedByName,
                                 Timestamp assignedAt, String assignmentReason) {
        this.receivingDepartmentId = receivingDepartmentId;
        this.categoryName = categoryName;
        this.currentRevisionNumber = currentRevisionNumber;
        this.submittedAt = submittedAt;
        this.slaTargetSeconds = slaTargetSeconds;
        this.slaBaseDeadline = slaBaseDeadline;
        this.slaEffectiveDeadline = slaEffectiveDeadline;
        this.requiredHodSignatures = requiredHodSignatures;
        this.recordedPhysicalSignatures = recordedPhysicalSignatures;
        this.currentCycleNumber = currentCycleNumber;
        this.currentCycleStatus = currentCycleStatus;
        this.pendingStageId = pendingStageId;
        this.pendingStageCode = pendingStageCode;
        this.pendingStageType = pendingStageType;
        this.pendingStageDepartmentName = pendingStageDepartmentName;
        this.currentAssigneeName = currentAssigneeName;
        this.assignedByName = assignedByName;
        this.assignedAt = assignedAt;
        this.assignmentReason = assignmentReason;
    }

    public long getReceivingDepartmentId() {
        return receivingDepartmentId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public int getCurrentRevisionNumber() {
        return currentRevisionNumber;
    }

    public Timestamp getSubmittedAt() {
        return submittedAt;
    }

    public Integer getSlaTargetSeconds() {
        return slaTargetSeconds;
    }

    public Timestamp getSlaBaseDeadline() {
        return slaBaseDeadline;
    }

    public Timestamp getSlaEffectiveDeadline() {
        return slaEffectiveDeadline;
    }

    public int getRequiredHodSignatures() {
        return requiredHodSignatures;
    }

    public int getRecordedPhysicalSignatures() {
        return recordedPhysicalSignatures;
    }

    public Integer getCurrentCycleNumber() {
        return currentCycleNumber;
    }

    public String getCurrentCycleStatus() {
        return currentCycleStatus;
    }

    public Long getPendingStageId() {
        return pendingStageId;
    }

    public String getPendingStageCode() {
        return pendingStageCode;
    }

    public String getPendingStageType() {
        return pendingStageType;
    }

    public String getPendingStageDepartmentName() {
        return pendingStageDepartmentName;
    }

    public String getCurrentAssigneeName() {
        return currentAssigneeName;
    }

    public String getAssignedByName() {
        return assignedByName;
    }

    public Timestamp getAssignedAt() {
        return assignedAt;
    }

    public String getAssignmentReason() {
        return assignmentReason;
    }
}
