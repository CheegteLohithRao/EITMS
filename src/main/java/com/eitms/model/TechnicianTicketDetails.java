package com.eitms.model;

import java.sql.Timestamp;
import java.util.List;

public final class TechnicianTicketDetails {
    private final boolean currentAssignmentForUser;
    private final Long currentAssignmentId;
    private final String currentAssigneeName;
    private final Timestamp assignedAt;
    private final boolean accepted;
    private final Timestamp acceptedAt;
    private final Timestamp workStartedAt;
    private final List<AssignmentHistory> assignmentHistory;
    private final List<TechnicianWorkLogEntry> workLogs;
    private final List<HoldInterval> holdIntervals;
    private final List<Resolution> resolutions;

    public TechnicianTicketDetails(boolean currentAssignmentForUser, Long currentAssignmentId,
                                   String currentAssigneeName, Timestamp assignedAt,
                                   boolean accepted, Timestamp acceptedAt, Timestamp workStartedAt,
                                   List<AssignmentHistory> assignmentHistory,
                                   List<TechnicianWorkLogEntry> workLogs,
                                   List<HoldInterval> holdIntervals, List<Resolution> resolutions) {
        this.currentAssignmentForUser = currentAssignmentForUser;
        this.currentAssignmentId = currentAssignmentId;
        this.currentAssigneeName = currentAssigneeName;
        this.assignedAt = assignedAt;
        this.accepted = accepted;
        this.acceptedAt = acceptedAt;
        this.workStartedAt = workStartedAt;
        this.assignmentHistory = List.copyOf(assignmentHistory);
        this.workLogs = List.copyOf(workLogs);
        this.holdIntervals = List.copyOf(holdIntervals);
        this.resolutions = List.copyOf(resolutions);
    }

    public boolean isCurrentAssignmentForUser() {
        return currentAssignmentForUser;
    }

    public Long getCurrentAssignmentId() {
        return currentAssignmentId;
    }

    public String getCurrentAssigneeName() {
        return currentAssigneeName;
    }

    public Timestamp getAssignedAt() {
        return assignedAt;
    }

    public boolean isAccepted() {
        return accepted;
    }

    public Timestamp getAcceptedAt() {
        return acceptedAt;
    }

    public Timestamp getWorkStartedAt() {
        return workStartedAt;
    }

    public List<AssignmentHistory> getAssignmentHistory() {
        return assignmentHistory;
    }

    public List<TechnicianWorkLogEntry> getWorkLogs() {
        return workLogs;
    }

    public List<HoldInterval> getHoldIntervals() {
        return holdIntervals;
    }

    public List<Resolution> getResolutions() {
        return resolutions;
    }

    public static final class AssignmentHistory {
        private final long assignmentId;
        private final String assigneeName;
        private final String assignedByName;
        private final Timestamp assignedAt;
        private final Timestamp endedAt;
        private final String reason;
        private final Timestamp acceptedAt;
        private final Timestamp workStartedAt;

        public AssignmentHistory(long assignmentId, String assigneeName, String assignedByName,
                                 Timestamp assignedAt, Timestamp endedAt, String reason,
                                 Timestamp acceptedAt, Timestamp workStartedAt) {
            this.assignmentId = assignmentId;
            this.assigneeName = assigneeName;
            this.assignedByName = assignedByName;
            this.assignedAt = assignedAt;
            this.endedAt = endedAt;
            this.reason = reason;
            this.acceptedAt = acceptedAt;
            this.workStartedAt = workStartedAt;
        }

        public long getAssignmentId() {
            return assignmentId;
        }

        public String getAssigneeName() {
            return assigneeName;
        }

        public String getAssignedByName() {
            return assignedByName;
        }

        public Timestamp getAssignedAt() {
            return assignedAt;
        }

        public Timestamp getEndedAt() {
            return endedAt;
        }

        public String getReason() {
            return reason;
        }

        public Timestamp getAcceptedAt() {
            return acceptedAt;
        }

        public Timestamp getWorkStartedAt() {
            return workStartedAt;
        }
    }

    public static final class HoldInterval {
        private final Timestamp startedAt;
        private final Timestamp endedAt;
        private final String reason;

        public HoldInterval(Timestamp startedAt, Timestamp endedAt, String reason) {
            this.startedAt = startedAt;
            this.endedAt = endedAt;
            this.reason = reason;
        }

        public Timestamp getStartedAt() {
            return startedAt;
        }

        public Timestamp getEndedAt() {
            return endedAt;
        }

        public String getReason() {
            return reason;
        }
    }

    public static final class Resolution {
        private final String technicianName;
        private final String summary;
        private final Timestamp resolvedAt;
        private final String verificationStatus;
        private final String verifiedByName;
        private final Timestamp verifiedAt;
        private final String verificationRemarks;

        public Resolution(String technicianName, String summary, Timestamp resolvedAt,
                          String verificationStatus) {
            this(technicianName, summary, resolvedAt, verificationStatus, null, null, null);
        }

        public Resolution(String technicianName, String summary, Timestamp resolvedAt,
                          String verificationStatus, String verifiedByName,
                          Timestamp verifiedAt, String verificationRemarks) {
            this.technicianName = technicianName;
            this.summary = summary;
            this.resolvedAt = resolvedAt;
            this.verificationStatus = verificationStatus;
            this.verifiedByName = verifiedByName;
            this.verifiedAt = verifiedAt;
            this.verificationRemarks = verificationRemarks;
        }

        public String getTechnicianName() {
            return technicianName;
        }

        public String getSummary() {
            return summary;
        }

        public Timestamp getResolvedAt() {
            return resolvedAt;
        }

        public String getVerificationStatus() {
            return verificationStatus;
        }

        public String getVerifiedByName() {
            return verifiedByName;
        }

        public Timestamp getVerifiedAt() {
            return verifiedAt;
        }

        public String getVerificationRemarks() {
            return verificationRemarks;
        }
    }
}
