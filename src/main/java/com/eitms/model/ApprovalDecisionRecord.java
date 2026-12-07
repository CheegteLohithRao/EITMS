package com.eitms.model;

import java.sql.Timestamp;

public final class ApprovalDecisionRecord {
    private final int cycleNumber;
    private final String stageCode;
    private final String stageType;
    private final String departmentName;
    private final String decision;
    private final String decisionRemark;
    private final String approverName;
    private final Timestamp decidedAt;

    public ApprovalDecisionRecord(int cycleNumber, String stageCode, String stageType,
                                  String departmentName, String decision, String decisionRemark,
                                  String approverName, Timestamp decidedAt) {
        this.cycleNumber = cycleNumber;
        this.stageCode = stageCode;
        this.stageType = stageType;
        this.departmentName = departmentName;
        this.decision = decision;
        this.decisionRemark = decisionRemark;
        this.approverName = approverName;
        this.decidedAt = decidedAt;
    }

    public int getCycleNumber() {
        return cycleNumber;
    }

    public String getStageCode() {
        return stageCode;
    }

    public String getStageType() {
        return stageType;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public String getDecision() {
        return decision;
    }

    public String getDecisionRemark() {
        return decisionRemark;
    }

    public String getApproverName() {
        return approverName;
    }

    public Timestamp getDecidedAt() {
        return decidedAt;
    }
}
