package com.eitms.security;

public record RoleAssignment(long assignmentId, String roleCode, String scopeType, Long departmentId) {
    public String getRoleCode() {
        return roleCode;
    }

    public String getScopeType() {
        return scopeType;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public boolean appliesTo(long departmentId) {
        return "ORGANIZATION".equals(scopeType)
                || ("DEPARTMENT".equals(scopeType) && this.departmentId != null
                && this.departmentId == departmentId);
    }

    public boolean isOrganizationScoped() {
        return "ORGANIZATION".equals(scopeType);
    }
}
