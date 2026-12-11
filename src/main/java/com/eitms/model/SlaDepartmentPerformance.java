package com.eitms.model;

public record SlaDepartmentPerformance(long departmentId, String departmentName,
                                       long resolvedCount, long breachCount,
                                       long approachingCount, long averageResolutionSeconds) {
    public long getDepartmentId() { return departmentId; }
    public String getDepartmentName() { return departmentName; }
    public long getResolvedCount() { return resolvedCount; }
    public long getBreachCount() { return breachCount; }
    public long getApproachingCount() { return approachingCount; }
    public long getAverageResolutionSeconds() { return averageResolutionSeconds; }
    public double getCompliancePercent() {
        long total = resolvedCount + breachCount;
        return total == 0 ? 100.0 : resolvedCount * 100.0 / total;
    }
}
