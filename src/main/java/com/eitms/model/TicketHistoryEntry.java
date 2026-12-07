package com.eitms.model;

import java.sql.Timestamp;

public final class TicketHistoryEntry {
    private final String eventCode;
    private final String previousStatus;
    private final String newStatus;
    private final String actorName;
    private final Timestamp happenedAt;

    public TicketHistoryEntry(String eventCode, String previousStatus, String newStatus,
                              String actorName, Timestamp happenedAt) {
        this.eventCode = eventCode;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.actorName = actorName;
        this.happenedAt = happenedAt;
    }

    public String getEventCode() {
        return eventCode;
    }

    public String getPreviousStatus() {
        return previousStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public String getActorName() {
        return actorName;
    }

    public Timestamp getHappenedAt() {
        return happenedAt;
    }
}
