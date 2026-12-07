package com.eitms.security;

import java.util.Set;

public record TicketVisibility(long userId, boolean organizationAdmin,
                               Set<Long> hodDepartments, Set<Long> technicianDepartments) {
    public TicketVisibility {
        hodDepartments = Set.copyOf(hodDepartments);
        technicianDepartments = Set.copyOf(technicianDepartments);
    }

    public static TicketVisibility from(long userId, AccessContext access) {
        return new TicketVisibility(
                userId,
                access.hasOrganizationRole("ADMIN"),
                access.departmentsForRole("HOD"),
                access.departmentsForRole("TECHNICIAN"));
    }
}
