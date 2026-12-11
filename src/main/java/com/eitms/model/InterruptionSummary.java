package com.eitms.model;

import java.sql.Timestamp;

public final class InterruptionSummary {
    private final long interruptionId,pausedTicketId,higherPriorityTicketId,technicianUserId;
    private final String pausedTicketNumber,pausedPriority,higherTicketNumber,higherPriority,technicianName,reason,status;
    private final Timestamp startedAt,resolvedAt,resumedAt;
    public InterruptionSummary(long interruptionId,long pausedTicketId,String pausedTicketNumber,String pausedPriority,
            long higherPriorityTicketId,String higherTicketNumber,String higherPriority,long technicianUserId,
            String technicianName,String reason,Timestamp startedAt,Timestamp resolvedAt,Timestamp resumedAt,String status){
        this.interruptionId=interruptionId;this.pausedTicketId=pausedTicketId;this.pausedTicketNumber=pausedTicketNumber;
        this.pausedPriority=pausedPriority;this.higherPriorityTicketId=higherPriorityTicketId;
        this.higherTicketNumber=higherTicketNumber;this.higherPriority=higherPriority;this.technicianUserId=technicianUserId;
        this.technicianName=technicianName;this.reason=reason;this.startedAt=startedAt;this.resolvedAt=resolvedAt;
        this.resumedAt=resumedAt;this.status=status;
    }
    public long getInterruptionId(){return interruptionId;} public long getPausedTicketId(){return pausedTicketId;}
    public String getPausedTicketNumber(){return pausedTicketNumber;} public String getPausedPriority(){return pausedPriority;}
    public long getHigherPriorityTicketId(){return higherPriorityTicketId;} public String getHigherTicketNumber(){return higherTicketNumber;}
    public String getHigherPriority(){return higherPriority;} public long getTechnicianUserId(){return technicianUserId;}
    public String getTechnicianName(){return technicianName;} public String getReason(){return reason;}
    public Timestamp getStartedAt(){return startedAt;} public Timestamp getResolvedAt(){return resolvedAt;}
    public Timestamp getResumedAt(){return resumedAt;} public String getStatus(){return status;}
    public boolean isActive(){return "ACTIVE".equals(status);}
}
