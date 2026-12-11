package com.eitms.service;

import com.eitms.security.AccessContext;
import com.eitms.security.RoleAssignment;
import com.eitms.security.SessionUser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdminManagementServiceTest {
    @Test
    void requiresOrganizationAdminForEveryOrganizationWideOperation(){
        AdminManagementService service=new AdminManagementService(null,null);
        SessionUser hod=new SessionUser(101,10L,"HoD","hod@example.test","Ops");
        AccessContext scoped=new AccessContext(List.of(new RoleAssignment(1,"HOD","DEPARTMENT",10L)),List.of());
        assertThrows(SecurityException.class,()->service.createUser(hod,scoped,10L,"E-1","Person",
                "person@example.test",List.of("EMPLOYEE"),true));
        assertThrows(SecurityException.class,()->service.saveDepartment(hod,scoped,null,"OPS","Operations",
                null,false,null));
    }

    @Test
    void validatesDepartmentScopedRoleAssignmentAndOrganizationAdminScope(){
        AdminManagementService.UserInput employee=AdminManagementService.validateUser(12L,"E-12",
                "Employee","EMPLOYEE@EXAMPLE.TEST",List.of("employee","TECHNICIAN"));
        assertEquals(12L,employee.departmentId());
        assertEquals(List.of("EMPLOYEE","TECHNICIAN"),employee.roles());
        assertEquals("employee@example.test",employee.email());
        assertThrows(IllegalArgumentException.class,()->AdminManagementService.validateUser(null,
                "E-1","Employee","person@example.test",List.of("EMPLOYEE")));
        assertThrows(IllegalArgumentException.class,()->AdminManagementService.validateUser(10L,
                "","Admin","admin@example.test",List.of("ADMIN")));
        assertNull(AdminManagementService.validateUser(null,"","Admin","admin@example.test",
                List.of("ADMIN")).departmentId());
        assertThrows(IllegalArgumentException.class,()->AdminManagementService.validateUser(10L,
                "E-1","Person","person@example.test",List.of("SUPERUSER")));
    }

    @Test
    void preventsDeactivationOrDemotionOfLastActiveAdministrator(){
        assertTrue(AdminManagementService.wouldRemoveLastAdmin(true,true,1));
        assertFalse(AdminManagementService.wouldRemoveLastAdmin(true,true,2));
        assertFalse(AdminManagementService.wouldRemoveLastAdmin(true,false,1));
        assertFalse(AdminManagementService.wouldRemoveLastAdmin(false,true,1));
    }

    @Test
    void createsUnpredictableResetCredentialsSuitableForBcrypt(){
        String first=AdminManagementService.temporaryPassword();
        String second=AdminManagementService.temporaryPassword();
        assertNotEquals(first,second);
        assertTrue(first.length()>=32);
        String hash=org.mindrot.jbcrypt.BCrypt.hashpw(first,org.mindrot.jbcrypt.BCrypt.gensalt(4));
        assertTrue(org.mindrot.jbcrypt.BCrypt.checkpw(first,hash));
        assertFalse(hash.equals(first));
    }
}
