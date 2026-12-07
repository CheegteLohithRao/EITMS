package com.eitms.model;

public final class EligibleAssignee {
    private final long userId;
    private final String fullName;
    private final String email;
    private final String roleCode;
    private final long roleAssignmentId;
    private final long ongoingCount;
    private final long completedCount;

    public EligibleAssignee(long userId, String fullName, String email, String roleCode,
                            long roleAssignmentId, long ongoingCount, long completedCount) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.roleCode = roleCode;
        this.roleAssignmentId = roleAssignmentId;
        this.ongoingCount = ongoingCount;
        this.completedCount = completedCount;
    }

    public long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getRoleCode() {
        return roleCode;
    }

    public long getRoleAssignmentId() {
        return roleAssignmentId;
    }

    public long getOngoingCount() {
        return ongoingCount;
    }

    public long getCompletedCount() {
        return completedCount;
    }
}
