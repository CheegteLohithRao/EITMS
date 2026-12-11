package com.eitms.model;

public record SlaPolicyTarget(long policyVersionId, String policyCode, int versionNumber,
                              String description, long targetId, long requestTypeId,
                              String requestTypeName, String priorityCode, int targetSeconds) {
    public long getPolicyVersionId() { return policyVersionId; }
    public String getPolicyCode() { return policyCode; }
    public int getVersionNumber() { return versionNumber; }
    public String getDescription() { return description; }
    public long getTargetId() { return targetId; }
    public long getRequestTypeId() { return requestTypeId; }
    public String getRequestTypeName() { return requestTypeName; }
    public String getPriorityCode() { return priorityCode; }
    public int getTargetSeconds() { return targetSeconds; }
}
