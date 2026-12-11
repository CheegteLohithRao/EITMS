package com.eitms.model;

public record AdminDepartment(long departmentId, String code, String name, String description,
                              boolean active, Long hodUserId, String hodName,
                              long employeeCount, long technicianCount) {
    public Long getDepartmentId() { return departmentId; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public boolean isActive() { return active; }
    public Long getHodUserId() { return hodUserId; }
    public String getHodName() { return hodName; }
    public long getEmployeeCount() { return employeeCount; }
    public long getTechnicianCount() { return technicianCount; }
}
