package com.eitms.model;

public record SlaPriorityPerformance(String priorityCode, long ticketCount,
                                     long resolvedCount, long breachCount) {
    public String getPriorityCode() { return priorityCode; }
    public long getTicketCount() { return ticketCount; }
    public long getResolvedCount() { return resolvedCount; }
    public long getBreachCount() { return breachCount; }
    public double getCompliancePercent() {
        long total = resolvedCount + breachCount;
        return total == 0 ? 100.0 : resolvedCount * 100.0 / total;
    }
}
