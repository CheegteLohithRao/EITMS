package com.eitms.security;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class AccessContext {
    private final List<RoleAssignment> roleAssignments;
    private final List<PermissionGrant> permissionGrants;

    public AccessContext(List<RoleAssignment> roleAssignments, List<PermissionGrant> permissionGrants) {
        this.roleAssignments = List.copyOf(roleAssignments);
        this.permissionGrants = List.copyOf(permissionGrants);
    }

    public List<RoleAssignment> getRoleAssignments() {
        return roleAssignments;
    }

    public List<PermissionGrant> getPermissionGrants() {
        return permissionGrants;
    }

    public boolean hasRole(String roleCode, long departmentId) {
        return roleAssignments.stream()
                .anyMatch(assignment -> assignment.roleCode().equals(roleCode)
                        && assignment.appliesTo(departmentId));
    }

    public boolean hasOrganizationRole(String roleCode) {
        return roleAssignments.stream()
                .anyMatch(assignment -> assignment.roleCode().equals(roleCode)
                        && assignment.isOrganizationScoped());
    }

    public boolean hasPermission(String permissionCode, long departmentId) {
        return permissionGrants.stream()
                .anyMatch(grant -> grant.permissionCode().equals(permissionCode)
                        && grant.appliesTo(departmentId));
    }

    public boolean canSubmitFor(Long departmentId) {
        return departmentId != null && hasRole("EMPLOYEE", departmentId);
    }

    public Set<Long> departmentsForRole(String roleCode) {
        Set<Long> departments = new TreeSet<>();
        for (RoleAssignment assignment : roleAssignments) {
            if (assignment.roleCode().equals(roleCode)
                    && "DEPARTMENT".equals(assignment.scopeType())
                    && assignment.departmentId() != null) {
                departments.add(assignment.departmentId());
            }
        }
        return Set.copyOf(departments);
    }

    public boolean hasAnyRole() {
        return !roleAssignments.isEmpty();
    }

    public boolean canViewInternalComments(long departmentId, long userId, long assignedUserId) {
        return hasOrganizationRole("ADMIN")
                || hasRole("HOD", departmentId)
                || (userId == assignedUserId && AssignedWorkerPolicy.canWork(this, departmentId));
    }
}
