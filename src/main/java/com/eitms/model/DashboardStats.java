package com.eitms.model;

public final class DashboardStats {
    private final long total;
    private final long pendingApproval;
    private final long inProgress;
    private final long overdue;

    public DashboardStats(long total, long pendingApproval, long inProgress, long overdue) {
        this.total = total;
        this.pendingApproval = pendingApproval;
        this.inProgress = inProgress;
        this.overdue = overdue;
    }

    public long getTotal() {
        return total;
    }

    public long getPendingApproval() {
        return pendingApproval;
    }

    public long getInProgress() {
        return inProgress;
    }

    public long getOverdue() {
        return overdue;
    }
}
