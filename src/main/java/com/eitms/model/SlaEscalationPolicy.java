package com.eitms.model;
public record SlaEscalationPolicy(int warningPercent,int criticalPercent,boolean notifyAdminsForCritical){
    public int getWarningPercent(){return warningPercent;}
    public int getCriticalPercent(){return criticalPercent;}
    public boolean isNotifyAdminsForCritical(){return notifyAdminsForCritical;}
}
