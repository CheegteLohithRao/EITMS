package com.eitms.model;

public record AdminUser(long userId, Long departmentId, String departmentName, String employeeCode,
                        String fullName, String email, String status, boolean administrator,
                        String roles) {
    public Long getUserId() { return userId; }
    public Long getDepartmentId() { return departmentId; }
    public String getDepartmentName() { return departmentName; }
    public String getEmployeeCode() { return employeeCode; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getStatus() { return status; }
    public boolean isAdministrator() { return administrator; }
    public String getRoles() { return roles; }
}
