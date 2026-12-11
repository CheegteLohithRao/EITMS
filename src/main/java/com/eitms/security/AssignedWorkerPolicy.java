package com.eitms.security;

/** Authorization helpers for users assigned to perform ticket work. */
public final class AssignedWorkerPolicy {
    private AssignedWorkerPolicy() {
    }

    /**
     * Assigned work may be performed by a technician or an employee who has
     * an active role assignment in the ticket's department.
     */
    public static boolean canWork(AccessContext access, long departmentId) {
        return access != null && (access.hasRole("TECHNICIAN", departmentId)
                || access.hasRole("EMPLOYEE", departmentId));
    }
}
