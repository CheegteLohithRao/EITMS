package com.eitms.security;

public record PermissionGrant(String permissionCode, String scopeType, Long departmentId) {
    public boolean appliesTo(long departmentId) {
        return "ORGANIZATION".equals(scopeType)
                || ("DEPARTMENT".equals(scopeType) && this.departmentId != null
                && this.departmentId == departmentId);
    }
}
