package com.eitms.model;

public final class HodDashboardStats {
    private final long pendingApprovals;
    private final long approvedUnassigned;
    private final long assignedInDepartment;
    private final long rejected;
    private final long criticalAndHigh;

    public HodDashboardStats(long pendingApprovals, long approvedUnassigned,
                             long assignedInDepartment, long rejected, long criticalAndHigh) {
        this.pendingApprovals = pendingApprovals;
        this.approvedUnassigned = approvedUnassigned;
        this.assignedInDepartment = assignedInDepartment;
        this.rejected = rejected;
        this.criticalAndHigh = criticalAndHigh;
    }

    public long getPendingApprovals() {
        return pendingApprovals;
    }

    public long getApprovedUnassigned() {
        return approvedUnassigned;
    }

    public long getAssignedInDepartment() {
        return assignedInDepartment;
    }

    public long getRejected() {
        return rejected;
    }

    public long getCriticalAndHigh() {
        return criticalAndHigh;
    }
}
