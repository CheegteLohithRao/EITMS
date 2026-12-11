package com.eitms.model;

import java.time.Instant;

public record NotificationItem(long notificationId,Long ticketId,String ticketNumber,
                               String type,String title,String message,Instant createdAt,
                               Instant readAt) {
    public Long getNotificationId(){return notificationId;}
    public Long getTicketId(){return ticketId;}
    public String getTicketNumber(){return ticketNumber;}
    public String getType(){return type;}
    public String getTitle(){return title;}
    public String getMessage(){return message;}
    public Instant getCreatedAt(){return createdAt;}
    public Instant getReadAt(){return readAt;}
    public boolean isUnread(){return readAt==null;}
}
