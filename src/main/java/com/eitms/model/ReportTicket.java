package com.eitms.model;
import java.time.Instant;
public record ReportTicket(long ticketId,String ticketNumber,String subject,String requester,
        String requestingDepartment,String receivingDepartment,String requestType,String priority,
        String status,Instant submittedAt,Instant closedAt,Long slaRemainingSeconds,boolean slaBreached){
    public long getTicketId(){return ticketId;} public String getTicketNumber(){return ticketNumber;}
    public String getSubject(){return subject;} public String getRequester(){return requester;}
    public String getRequestingDepartment(){return requestingDepartment;} public String getReceivingDepartment(){return receivingDepartment;}
    public String getRequestType(){return requestType;} public String getPriority(){return priority;}
    public String getStatus(){return status;} public Instant getSubmittedAt(){return submittedAt;}
    public Instant getClosedAt(){return closedAt;} public Long getSlaRemainingSeconds(){return slaRemainingSeconds;}
    public boolean isSlaBreached(){return slaBreached;}
}
