package com.eitms.model;

public final class TechnicianWorkload {
    private final long userId,activeAssignments,criticalAssignments,highAssignments,interruptedAssignments,completedAssignments;
    private final String fullName;
    public TechnicianWorkload(long userId,String fullName,long activeAssignments,long criticalAssignments,
                              long highAssignments,long interruptedAssignments,long completedAssignments){
        this.userId=userId;this.fullName=fullName;this.activeAssignments=activeAssignments;
        this.criticalAssignments=criticalAssignments;this.highAssignments=highAssignments;
        this.interruptedAssignments=interruptedAssignments;this.completedAssignments=completedAssignments;
    }
    public long getUserId(){return userId;} public String getFullName(){return fullName;}
    public long getActiveAssignments(){return activeAssignments;} public long getCriticalAssignments(){return criticalAssignments;}
    public long getHighAssignments(){return highAssignments;} public long getInterruptedAssignments(){return interruptedAssignments;}
    public long getCompletedAssignments(){return completedAssignments;}
}
