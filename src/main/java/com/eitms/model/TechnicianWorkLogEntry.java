package com.eitms.model;

import java.sql.Timestamp;

public final class TechnicianWorkLogEntry {
    private final long workLogId;
    private final String ticketNumber;
    private final String contributorName;
    private final String workSummary;
    private final Timestamp startedAt;
    private final Timestamp endedAt;
    private final Timestamp recordedAt;

    public TechnicianWorkLogEntry(long workLogId, String ticketNumber, String contributorName,
                                  String workSummary, Timestamp startedAt,
                                  Timestamp endedAt, Timestamp recordedAt) {
        this.workLogId = workLogId;
        this.ticketNumber = ticketNumber;
        this.contributorName = contributorName;
        this.workSummary = workSummary;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
        this.recordedAt = recordedAt;
    }

    public long getWorkLogId() {
        return workLogId;
    }

    public String getTicketNumber() {
        return ticketNumber;
    }

    public String getContributorName() {
        return contributorName;
    }

    public String getWorkSummary() {
        return workSummary;
    }

    public Timestamp getStartedAt() {
        return startedAt;
    }

    public Timestamp getEndedAt() {
        return endedAt;
    }

    public Timestamp getRecordedAt() {
        return recordedAt;
    }
}
