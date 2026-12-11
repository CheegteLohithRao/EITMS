package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.AdminManagementDao;
import com.eitms.model.AdminDepartment;
import com.eitms.model.AdminUser;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import org.mindrot.jbcrypt.BCrypt;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Organization administration with server-side authorization and transactional audit. */
public final class AdminManagementService {
    private static final Pattern EMAIL=Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern EMPLOYEE_CODE=Pattern.compile("^[A-Za-z0-9._-]{1,40}$");
    private static final Set<String> ROLES=Set.of("ADMIN","HOD","EMPLOYEE","TECHNICIAN");
    private static final SecureRandom RANDOM=new SecureRandom();
    private static final int PAGE_SIZE=20;
    private final DatabaseConnectionProvider connections;
    private final AdminManagementDao dao;

    public AdminManagementService(DatabaseConnectionProvider connections,AdminManagementDao dao){
        this.connections=connections;this.dao=dao;
    }

    public List<AdminDepartment> departments(SessionUser actor,AccessContext access,String search,
            String status,int page)throws SQLException{
        requireAdmin(actor,access);return dao.departments(cleanSearch(search),departmentStatus(status),page(page),PAGE_SIZE);
    }
    public long departmentPages(SessionUser actor,AccessContext access,String search,String status)
            throws SQLException{
        requireAdmin(actor,access);return pages(dao.countDepartments(cleanSearch(search),departmentStatus(status)));
    }
    public List<AdminUser> users(SessionUser actor,AccessContext access,String search,String role,
            String status,Long department,int page)throws SQLException{
        requireAdmin(actor,access);return dao.users(cleanSearch(search),userRole(role),userStatus(status),
                department,page(page),PAGE_SIZE);
    }
    public long userPages(SessionUser actor,AccessContext access,String search,String role,String status,
            Long department)throws SQLException{
        requireAdmin(actor,access);return pages(dao.countUsers(cleanSearch(search),userRole(role),
                userStatus(status),department));
    }
    public List<AdminDepartment> departmentOptions(SessionUser actor,AccessContext access)throws SQLException{
        requireAdmin(actor,access);return dao.departments("","ALL",1,1000);
    }
    public List<AdminUser> hodOptions(SessionUser actor,AccessContext access)throws SQLException{
        requireAdmin(actor,access);return dao.eligibleHods();
    }

    public void saveDepartment(SessionUser actor,AccessContext access,Long id,String code,String name,
            String description,boolean active,Long hodUserId)throws SQLException{
        requireAdmin(actor,access);code=normalizeCode(code,32,"department code");
        name=required(name,120,"department name");description=optional(description,500);
        if(id!=null&&id<=0)throw new IllegalArgumentException("Invalid department.");
        if(hodUserId!=null&&hodUserId<=0)throw new IllegalArgumentException("Invalid HoD selection.");
        if(active&&hodUserId==null)throw new IllegalArgumentException("An active department requires a designated HoD.");
        final String finalCode=code,finalName=name,finalDescription=description;
        inTransaction(c->{
            long departmentId;
            if(id==null){departmentId=dao.createDepartment(c,finalCode,finalName,finalDescription,false);}
            else{dao.lockDepartment(c,id);departmentId=id;}
            if(hodUserId!=null){
                dao.lockUser(c,hodUserId);
                if(!dao.userActive(c,hodUserId)||!java.util.Objects.equals(dao.departmentOfUser(c,hodUserId),departmentId))
                    throw new IllegalArgumentException("The selected HoD must be an active user in this department.");
                Long oldHod=dao.currentHod(c,departmentId);
                if(!java.util.Objects.equals(oldHod,hodUserId)) {
                    dao.revokeDepartmentHod(c,actor.getUserId(),departmentId);
                    dao.insertHodRole(c,actor.getUserId(),hodUserId,departmentId);
                }
            }else{
                Long oldHod=dao.currentHod(c,departmentId);
                if(oldHod!=null)dao.revokeDepartmentHod(c,actor.getUserId(),departmentId);
            }
            dao.editDepartment(c,departmentId,finalCode,finalName,finalDescription,active);
            dao.audit(c,actor.getUserId(),id==null?"DEPARTMENT_CREATED":"DEPARTMENT_UPDATED",
                    "DEPARTMENT",departmentId,null,
                    "{\"code\":\""+json(finalCode)+"\",\"name\":\""+json(finalName)+"\",\"active\":"+active+"}",
                    "Department details or HoD changed through administration.");
        });
    }

    public String createUser(SessionUser actor,AccessContext access,Long departmentId,String employeeCode,
            String fullName,String email,List<String> roles,boolean active)throws SQLException{
        requireAdmin(actor,access);UserInput input=validateUser(departmentId,employeeCode,fullName,email,roles);
        String temporaryPassword=temporaryPassword();String hash=BCrypt.hashpw(temporaryPassword,BCrypt.gensalt(12));
        inTransaction(c->{
            validateDepartment(c,input.departmentId,input.roles,!input.roles.contains("HOD"));
            long userId=dao.createUser(c,input.departmentId,input.employeeCode,input.fullName,input.email,hash,
                    active?"ACTIVE":"DISABLED");
            applyRoles(c,actor.getUserId(),userId,input.departmentId,input.roles);
            dao.audit(c,actor.getUserId(),"USER_CREATED","USER",userId,null,
                    "{\"email\":\""+json(input.email)+"\",\"roles\":\""+json(String.join(",",input.roles))+"\"}",
                    "Account created; initial credential issued out-of-band by authorized admin.");
        });
        return temporaryPassword;
    }

    public String editUser(SessionUser actor,AccessContext access,long userId,Long departmentId,
            String employeeCode,String fullName,String email,List<String> roles,String status)throws SQLException{
        requireAdmin(actor,access);if(userId<=0)throw new IllegalArgumentException("Invalid user.");
        UserInput input=validateUser(departmentId,employeeCode,fullName,email,roles);
        String normalizedStatus=userStatus(status);if("ALL".equals(normalizedStatus))throw new IllegalArgumentException("Choose a valid account status.");
        inTransaction(c->{
            dao.lockUser(c,userId);boolean wasAdmin=dao.isAdmin(c,userId);
            Long oldDepartment=dao.departmentOfUser(c,userId);
            boolean newAdmin=input.roles.contains("ADMIN");
            if(wasAdmin&&!newAdmin||wasAdmin&& !"ACTIVE".equals(normalizedStatus))
                protectLastAdmin(c,userId);
            boolean existingInactiveDepartment=oldDepartment!=null&&java.util.Objects.equals(oldDepartment,input.departmentId);
            validateDepartment(c,input.departmentId,input.roles,!existingInactiveDepartment&&!input.roles.contains("HOD"));
            if(input.roles.contains("HOD")){
                dao.lockDepartment(c,input.departmentId);
                Long current=dao.currentHod(c,input.departmentId);
                if(current!=null&&current!=userId)throw new IllegalArgumentException("This department already has a designated HoD. Change it from Department Management.");
            }
            boolean currentlyHod=oldDepartment!=null&&dao.hasActiveDepartmentRole(c,userId,"HOD",oldDepartment);
            if(currentlyHod&&(!"ACTIVE".equals(normalizedStatus)||!input.roles.contains("HOD")
                    ||!java.util.Objects.equals(oldDepartment,input.departmentId)))
                throw new IllegalArgumentException("Change the department's designated HoD before deactivating or moving this HoD account.");
            dao.editUser(c,userId,input.departmentId,input.employeeCode,input.fullName,input.email,normalizedStatus);
            if(oldDepartment!=null)dao.revokeDepartmentRoles(c,actor.getUserId(),userId,oldDepartment,"User role or department assignment updated");
            dao.revokeOrganizationRoles(c,actor.getUserId(),userId);
            applyRoles(c,actor.getUserId(),userId,input.departmentId,input.roles);
            dao.audit(c,actor.getUserId(),"USER_UPDATED","USER",userId,null,
                    "{\"status\":\""+normalizedStatus+"\",\"departmentId\":"+(input.departmentId==null?"null":input.departmentId)+"}",
                    "User details, status or role assignments updated.");
        });
        return "User updated.";
    }

    public String resetPassword(SessionUser actor,AccessContext access,long userId)throws SQLException{
        requireAdmin(actor,access);if(userId<=0)throw new IllegalArgumentException("Invalid user.");
        String temporaryPassword=temporaryPassword();String hash=BCrypt.hashpw(temporaryPassword,BCrypt.gensalt(12));
        inTransaction(c->{dao.lockUser(c,userId);dao.setPasswordHash(c,userId,hash);
            dao.audit(c,actor.getUserId(),"USER_PASSWORD_RESET","USER",userId,null,null,
                    "Password reset by administrator; temporary credential displayed once.");});
        return temporaryPassword;
    }

    private void validateDepartment(Connection c,Long departmentId,List<String> roles,boolean activeRequired)throws SQLException{
        boolean needsDepartment=roles.stream().anyMatch(r->!"ADMIN".equals(r));
        if(needsDepartment&&departmentId!=null)dao.lockDepartment(c,departmentId);
        if(needsDepartment&&(departmentId==null||departmentId<=0
                ||(activeRequired&&!dao.isActiveDepartment(c,departmentId))))
            throw new IllegalArgumentException("Select an active department for department-scoped roles.");
        if(!needsDepartment&&departmentId!=null)
            throw new IllegalArgumentException("An organization administrator cannot have a home department.");
    }
    private void applyRoles(Connection c,long actor,long user,Long department,List<String> roles)throws SQLException{
        for(String role:roles){if("ADMIN".equals(role))dao.grantOrganizationAdmin(c,actor,user);
            else dao.grantRole(c,actor,user,role,department);}
    }
    private void protectLastAdmin(Connection c,long changingUser)throws SQLException{
        if(wouldRemoveLastAdmin(dao.isAdmin(c,changingUser),dao.userActive(c,changingUser),dao.activeAdminCount(c)))
            throw new IllegalArgumentException("The last active organization administrator cannot be deactivated or demoted.");
    }

    static boolean wouldRemoveLastAdmin(boolean administrator,boolean active,long activeAdminCount){
        return administrator&&active&&activeAdminCount<=1;
    }

    static UserInput validateUser(Long department,String employeeCode,String name,String email,
            List<String> requestedRoles){
        String fullName=required(name,160,"full name");String normalizedEmail=required(email,254,"email")
                .toLowerCase(Locale.ROOT);
        if(!EMAIL.matcher(normalizedEmail).matches())throw new IllegalArgumentException("Enter a valid email address.");
        String code=employeeCode==null?"":employeeCode.trim();
        List<String> roles=new ArrayList<>();
        if(requestedRoles!=null)for(String role:requestedRoles){String r=role==null?"":role.trim().toUpperCase(Locale.ROOT);
            if(!ROLES.contains(r))throw new IllegalArgumentException("Unsupported role assignment.");if(!roles.contains(r))roles.add(r);}
        if(roles.isEmpty())throw new IllegalArgumentException("Assign at least one supported role.");
        boolean scoped=roles.stream().anyMatch(r->!"ADMIN".equals(r));
        if(scoped&&department==null)throw new IllegalArgumentException("Department-scoped roles require a department.");
        if(scoped&&(code.isEmpty()||!EMPLOYEE_CODE.matcher(code).matches()))
            throw new IllegalArgumentException("Enter an employee code for department-scoped users.");
        if(!scoped){
            if(department!=null)throw new IllegalArgumentException("An organization administrator cannot have a home department.");
            code="";
        }
        if(roles.contains("HOD")&&department==null)throw new IllegalArgumentException("An HoD role requires a department.");
        return new UserInput(department,code.isEmpty()?null:code,fullName,normalizedEmail,List.copyOf(roles));
    }
    private static void requireAdmin(SessionUser actor,AccessContext access){
        if(actor==null||access==null||!access.hasOrganizationRole("ADMIN"))
            throw new SecurityException("An organization-scoped administrator role is required.");
    }
    static String temporaryPassword(){byte[] bytes=new byte[24];RANDOM.nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
    private static String required(String value,int max,String label){String v=value==null?"":value.trim();
        if(v.isEmpty()||v.length()>max)throw new IllegalArgumentException("Enter a valid "+label+" (maximum "+max+" characters).");return v;}
    private static String optional(String value,int max){String v=value==null?"":value.trim();if(v.length()>max)throw new IllegalArgumentException("Description is too long.");return v.isEmpty()?null:v;}
    private static String normalizeCode(String value,int max,String label){String v=required(value,max,label)
            .toUpperCase(Locale.ROOT).replaceAll("\\s+","-");
        if(!v.matches("[A-Z0-9][A-Z0-9._-]*"))throw new IllegalArgumentException("Use letters, numbers, dots, underscores or hyphens in the "+label+".");return v;}
    private static String cleanSearch(String s){return s==null?"":s.trim();}
    private static String departmentStatus(String s){return "ACTIVE".equals(s)||"INACTIVE".equals(s)?s:"ALL";}
    private static String userStatus(String s){return Set.of("ACTIVE","INVITED","SUSPENDED","DISABLED").contains(s)?s:"ALL";}
    private static String userRole(String s){return ROLES.contains(s)?s:"ALL";}
    private static int page(int p){return Math.max(1,Math.min(100000,p));}
    private static long pages(long count){return Math.max(1,(count+PAGE_SIZE-1)/PAGE_SIZE);}
    private static String json(String s){return s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r");}

    private void inTransaction(SqlWork work)throws SQLException{
        try(Connection c=connections.getConnection()){boolean auto=c.getAutoCommit();c.setAutoCommit(false);
            try{work.run(c);c.commit();}catch(SQLException|RuntimeException ex){try{c.rollback();}catch(SQLException rollback){ex.addSuppressed(rollback);}throw ex;}
            finally{c.setAutoCommit(auto);}}
    }
    @FunctionalInterface private interface SqlWork{void run(Connection c)throws SQLException;}
    record UserInput(Long departmentId,String employeeCode,String fullName,String email,List<String> roles){}
}
