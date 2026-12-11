package com.eitms.model;

public final class TechnicianDashboardStats {
    private final long newlyAssigned;
    private final long acceptedAwaitingWork;
    private final long inProgress;
    private final long onHold;
    private final long resolvedAwaitingVerification;
    private final long criticalAssignments;
    private final long highAssignments;
    private final long overdue;

    public TechnicianDashboardStats(long newlyAssigned, long acceptedAwaitingWork,
                                    long inProgress, long onHold,
                                    long resolvedAwaitingVerification,
                                    long criticalAssignments, long highAssignments, long overdue) {
        this.newlyAssigned = newlyAssigned;
        this.acceptedAwaitingWork = acceptedAwaitingWork;
        this.inProgress = inProgress;
        this.onHold = onHold;
        this.resolvedAwaitingVerification = resolvedAwaitingVerification;
        this.criticalAssignments = criticalAssignments;
        this.highAssignments = highAssignments;
        this.overdue = overdue;
    }

    public long getNewlyAssigned() {
        return newlyAssigned;
    }

    public long getAcceptedAwaitingWork() {
        return acceptedAwaitingWork;
    }

    public long getInProgress() {
        return inProgress;
    }

    public long getOnHold() {
        return onHold;
    }

    public long getResolvedAwaitingVerification() {
        return resolvedAwaitingVerification;
    }

    public long getCriticalAssignments() {
        return criticalAssignments;
    }

    public long getHighAssignments() {
        return highAssignments;
    }

    public long getOverdue() {
        return overdue;
    }
}
