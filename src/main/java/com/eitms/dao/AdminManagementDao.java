package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.AdminDepartment;
import com.eitms.model.AdminUser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** Persistence for organization-wide identity and department administration. */
public final class AdminManagementDao {
    private final DatabaseConnectionProvider connections;

    public AdminManagementDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public List<AdminDepartment> departments(String search, String status, int page, int pageSize)
            throws SQLException {
        int offset = Math.multiplyExact(page - 1, pageSize);
        String sql = """
                SELECT d.department_id,d.department_code,d.department_name,d.description,d.is_active,
                       hod.user_id AS hod_user_id,hod.full_name AS hod_name,
                       (SELECT COUNT(DISTINCT u.user_id) FROM users u
                         JOIN user_role_assignments r ON r.user_id=u.user_id
                          AND r.role_code='EMPLOYEE' AND r.scope_type='DEPARTMENT'
                          AND r.department_id=d.department_id AND r.revoked_at IS NULL
                          AND r.assigned_at<=UTC_TIMESTAMP(6)
                          AND (r.valid_until IS NULL OR r.valid_until>UTC_TIMESTAMP(6))
                         WHERE u.account_status='ACTIVE') AS employee_count,
                       (SELECT COUNT(DISTINCT u.user_id) FROM users u
                         JOIN user_role_assignments r ON r.user_id=u.user_id
                          AND r.role_code='TECHNICIAN' AND r.scope_type='DEPARTMENT'
                          AND r.department_id=d.department_id AND r.revoked_at IS NULL
                          AND r.assigned_at<=UTC_TIMESTAMP(6)
                          AND (r.valid_until IS NULL OR r.valid_until>UTC_TIMESTAMP(6))
                         WHERE u.account_status='ACTIVE') AS technician_count
                FROM departments d LEFT JOIN user_role_assignments hr
                  ON hr.role_code='HOD' AND hr.scope_type='DEPARTMENT'
                 AND hr.department_id=d.department_id AND hr.revoked_at IS NULL
                 AND hr.assigned_at<=UTC_TIMESTAMP(6)
                 AND (hr.valid_until IS NULL OR hr.valid_until>UTC_TIMESTAMP(6))
                LEFT JOIN users hod ON hod.user_id=hr.user_id
                WHERE (?='' OR d.department_name LIKE ? OR d.department_code LIKE ?)
                  AND (?='ALL' OR (?='ACTIVE' AND d.is_active=TRUE)
                       OR (?='INACTIVE' AND d.is_active=FALSE))
                ORDER BY d.department_name LIMIT ? OFFSET ?
                """;
        List<AdminDepartment> result = new ArrayList<>();
        try (Connection c = connections.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            String pattern = "%" + search.trim() + "%";
            ps.setString(1, search.trim()); ps.setString(2, pattern); ps.setString(3, pattern);
            ps.setString(4, status); ps.setString(5, status); ps.setString(6, status);
            ps.setInt(7, pageSize); ps.setInt(8, offset);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long hodId = rs.getLong("hod_user_id");
                    boolean hodMissing=rs.wasNull();
                    result.add(new AdminDepartment(rs.getLong("department_id"),
                            rs.getString("department_code"), rs.getString("department_name"),
                            rs.getString("description"), rs.getBoolean("is_active"),
                            hodMissing ? null : hodId, rs.getString("hod_name"),
                            rs.getLong("employee_count"), rs.getLong("technician_count")));
                }
            }
        }
        return List.copyOf(result);
    }

    public long countDepartments(String search, String status) throws SQLException {
        String sql="SELECT COUNT(*) FROM departments d WHERE (?='' OR d.department_name LIKE ? OR d.department_code LIKE ?) "+
                "AND (?='ALL' OR (?='ACTIVE' AND d.is_active=TRUE) OR (?='INACTIVE' AND d.is_active=FALSE))";
        try(Connection c=connections.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            String pattern="%"+search.trim()+"%";ps.setString(1,search.trim());ps.setString(2,pattern);
            ps.setString(3,pattern);ps.setString(4,status);ps.setString(5,status);ps.setString(6,status);
            try(ResultSet rs=ps.executeQuery()){rs.next();return rs.getLong(1);}
        }
    }

    public List<AdminUser> users(String search, String role, String status, Long departmentId,
                                 int page, int pageSize) throws SQLException {
        String sql = userQuery();
        List<AdminUser> result = new ArrayList<>();
        try (Connection c = connections.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bindUserFilters(ps, search, role, status, departmentId, page, pageSize);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) result.add(readUser(rs)); }
        }
        return List.copyOf(result);
    }

    public long countUsers(String search, String role, String status, Long departmentId)
            throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM (SELECT u.user_id
                  FROM users u LEFT JOIN departments d ON d.department_id=u.home_department_id
                  LEFT JOIN user_role_assignments r ON r.user_id=u.user_id AND r.revoked_at IS NULL
                    AND r.assigned_at<=UTC_TIMESTAMP(6)
                    AND (r.valid_until IS NULL OR r.valid_until>UTC_TIMESTAMP(6))
                  WHERE (?='' OR u.full_name LIKE ? OR u.email LIKE ? OR u.employee_code LIKE ?
                         OR d.department_name LIKE ?)
                    AND (?='ALL' OR r.role_code=?)
                    AND (?='ALL' OR u.account_status=?)
                    AND (? IS NULL OR u.home_department_id=?) GROUP BY u.user_id) q
                """;
        try (Connection c=connections.getConnection(); PreparedStatement ps=c.prepareStatement(sql)) {
            bindUserSearchFilters(ps,search,role,status,departmentId);
            try(ResultSet rs=ps.executeQuery()){rs.next();return rs.getLong(1);}
        }
    }

    public List<AdminUser> eligibleHods() throws SQLException {
        String sql = """
                SELECT u.user_id,u.home_department_id,d.department_name,u.employee_code,u.full_name,
                       u.email,u.account_status,FALSE AS administrator,'HOD' AS roles
                FROM users u JOIN departments d ON d.department_id=u.home_department_id
                WHERE u.account_status='ACTIVE'
                ORDER BY d.department_name,u.full_name
                """;
        List<AdminUser> result=new ArrayList<>();
        try(Connection c=connections.getConnection();PreparedStatement ps=c.prepareStatement(sql);
            ResultSet rs=ps.executeQuery()){while(rs.next())result.add(readUser(rs));}
        return List.copyOf(result);
    }

    public long createDepartment(Connection c, String code, String name, String description,
                                 boolean active) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("INSERT INTO departments " +
                "(department_code,department_name,description,is_active) VALUES(?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1,code);ps.setString(2,name);ps.setString(3,description);ps.setBoolean(4,active);
            ps.executeUpdate();try(ResultSet keys=ps.getGeneratedKeys()){keys.next();return keys.getLong(1);}
        }
    }

    public void editDepartment(Connection c,long id,String code,String name,String description,
                               boolean active) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("UPDATE departments SET department_code=?,"+
                " department_name=?,description=?,is_active=? WHERE department_id=?")) {
            ps.setString(1,code);ps.setString(2,name);ps.setString(3,description);ps.setBoolean(4,active);
            ps.setLong(5,id);if(ps.executeUpdate()!=1)throw new SQLException("Department not found.");
        }
    }

    public void revokeDepartmentHod(Connection c,long actorId,long departmentId) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("UPDATE user_role_assignments SET revoked_at=UTC_TIMESTAMP(6),"+
                "revoked_by_user_id=?,change_reason='Replaced by administrator' WHERE role_code='HOD' "+
                "AND scope_type='DEPARTMENT' AND department_id=? AND revoked_at IS NULL")){
            ps.setLong(1,actorId);ps.setLong(2,departmentId);ps.executeUpdate();
        }
    }

    public Long currentHod(Connection c,long departmentId) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT user_id FROM user_role_assignments WHERE role_code='HOD' " +
                "AND scope_type='DEPARTMENT' AND department_id=? AND revoked_at IS NULL " +
                "AND assigned_at<=UTC_TIMESTAMP(6) AND (valid_until IS NULL OR valid_until>UTC_TIMESTAMP(6))")){
            ps.setLong(1,departmentId);try(ResultSet rs=ps.executeQuery()){if(!rs.next())return null;return rs.getLong(1);}
        }
    }

    public void insertHodRole(Connection c,long actorId,long userId,long departmentId) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("INSERT INTO user_role_assignments " +
                "(user_id,role_code,scope_type,department_id,assigned_by_user_id,change_reason) " +
                "VALUES(?,'HOD','DEPARTMENT',?,?,'Designated department HoD')")){
            ps.setLong(1,userId);ps.setLong(2,departmentId);ps.setLong(3,actorId);ps.executeUpdate();
        }
    }

    public void revokeDepartmentRoles(Connection c,long actorId,long userId,long departmentId,
                                      String reason) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("UPDATE user_role_assignments SET revoked_at=UTC_TIMESTAMP(6),"+
                "revoked_by_user_id=?,change_reason=? WHERE user_id=? AND scope_type='DEPARTMENT' " +
                "AND department_id=? AND revoked_at IS NULL")){
            ps.setLong(1,actorId);ps.setString(2,reason);ps.setLong(3,userId);ps.setLong(4,departmentId);ps.executeUpdate();
        }
    }

    public void grantRole(Connection c,long actorId,long userId,String role,long departmentId)
            throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("INSERT INTO user_role_assignments " +
                "(user_id,role_code,scope_type,department_id,assigned_by_user_id,change_reason) " +
                "VALUES(?,?,'DEPARTMENT',?,?,'Assigned through admin user management')")){
            ps.setLong(1,userId);ps.setString(2,role);ps.setLong(3,departmentId);ps.setLong(4,actorId);ps.executeUpdate();
        }
    }

    public long createUser(Connection c,Long departmentId,String employeeCode,String name,String email,
                           String passwordHash,String status) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("INSERT INTO users " +
                "(home_department_id,employee_code,full_name,email,password_hash,account_status) " +
                "VALUES(?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
            if(departmentId==null)ps.setNull(1,Types.BIGINT);else ps.setLong(1,departmentId);
            ps.setString(2,employeeCode);ps.setString(3,name);ps.setString(4,email);ps.setString(5,passwordHash);
            ps.setString(6,status);ps.executeUpdate();try(ResultSet keys=ps.getGeneratedKeys()){keys.next();return keys.getLong(1);}
        }
    }

    public void editUser(Connection c,long id,Long departmentId,String employeeCode,String name,
                         String email,String status) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("UPDATE users SET home_department_id=?,employee_code=?,"+
                "full_name=?,email=?,account_status=? WHERE user_id=?")){
            if(departmentId==null)ps.setNull(1,Types.BIGINT);else ps.setLong(1,departmentId);
            ps.setString(2,employeeCode);ps.setString(3,name);ps.setString(4,email);ps.setString(5,status);ps.setLong(6,id);
            if(ps.executeUpdate()!=1)throw new SQLException("User not found.");
        }
    }

    public void setPasswordHash(Connection c,long id,String hash) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("UPDATE users SET password_hash=? WHERE user_id=?")){
            ps.setString(1,hash);ps.setLong(2,id);if(ps.executeUpdate()!=1)throw new SQLException("User not found.");
        }
    }

    public long activeAdminCount(Connection c) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT DISTINCT u.user_id FROM users u " +
                "JOIN user_role_assignments r ON r.user_id=u.user_id AND r.role_code='ADMIN' " +
                "AND r.scope_type='ORGANIZATION' AND r.department_id IS NULL AND r.revoked_at IS NULL " +
                "AND r.assigned_at<=UTC_TIMESTAMP(6) AND (r.valid_until IS NULL OR r.valid_until>UTC_TIMESTAMP(6)) " +
                "WHERE u.account_status='ACTIVE' ORDER BY u.user_id FOR UPDATE");ResultSet rs=ps.executeQuery()){
            long count=0;while(rs.next())count++;return count;
        }
    }

    public void lockUser(Connection c,long id) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT user_id FROM users WHERE user_id=? FOR UPDATE")){
            ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){if(!rs.next())throw new SQLException("User not found.");}
        }
    }

    public void lockDepartment(Connection c,long id) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT department_id FROM departments WHERE department_id=? FOR UPDATE")){
            ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){if(!rs.next())throw new SQLException("Department not found.");}
        }
    }

    public Long departmentOfUser(Connection c,long id) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT home_department_id FROM users WHERE user_id=?")){
            ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){if(!rs.next())return null;long v=rs.getLong(1);return rs.wasNull()?null:v;}
        }
    }

    public boolean hasActiveDepartmentRole(Connection c,long userId,String role,long departmentId)
            throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT 1 FROM user_role_assignments WHERE user_id=? " +
                "AND role_code=? AND scope_type='DEPARTMENT' AND department_id=? AND revoked_at IS NULL " +
                "AND assigned_at<=UTC_TIMESTAMP(6) AND (valid_until IS NULL OR valid_until>UTC_TIMESTAMP(6))")){
            ps.setLong(1,userId);ps.setString(2,role);ps.setLong(3,departmentId);
            try(ResultSet rs=ps.executeQuery()){return rs.next();}
        }
    }

    public boolean isActiveDepartment(Connection c,long id) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT is_active FROM departments WHERE department_id=?")){
            ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()&&rs.getBoolean(1);}
        }
    }

    public boolean userActive(Connection c,long id) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT account_status='ACTIVE' FROM users WHERE user_id=?")){
            ps.setLong(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()&&rs.getBoolean(1);}
        }
    }

    public boolean isAdmin(Connection c,long id) throws SQLException {
        return hasActiveOrganizationRole(c,id,"ADMIN");
    }

    public void revokeOrganizationRoles(Connection c,long actorId,long userId) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("UPDATE user_role_assignments SET revoked_at=UTC_TIMESTAMP(6),"+
                "revoked_by_user_id=?,change_reason='Administrator role removed through user management' " +
                "WHERE user_id=? AND scope_type='ORGANIZATION' AND revoked_at IS NULL")){
            ps.setLong(1,actorId);ps.setLong(2,userId);ps.executeUpdate();
        }
    }

    public void grantOrganizationAdmin(Connection c,long actorId,long userId) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("INSERT INTO user_role_assignments " +
                "(user_id,role_code,scope_type,department_id,assigned_by_user_id,change_reason) " +
                "VALUES(?,'ADMIN','ORGANIZATION',NULL,?,'Assigned through admin user management')")){
            ps.setLong(1,userId);ps.setLong(2,actorId);ps.executeUpdate();
        }
    }

    public void audit(Connection c,long actorId,String event,String entity,long entityId,
                      String previous,String next,String remarks) throws SQLException {
        String sql="INSERT INTO system_audit_events(actor_user_id,event_code,entity_type,entity_id,previous_value,new_value,remarks)"+
                " VALUES(?,?,?,?,IF(? IS NULL,NULL,CAST(? AS JSON)),IF(? IS NULL,NULL,CAST(? AS JSON)),?)";
        try(PreparedStatement ps=c.prepareStatement(sql)){
            ps.setLong(1,actorId);ps.setString(2,event);ps.setString(3,entity);ps.setLong(4,entityId);
            ps.setString(5,previous);ps.setString(6,previous);ps.setString(7,next);ps.setString(8,next);ps.setString(9,remarks);
            ps.executeUpdate();
        }
    }

    private boolean hasActiveOrganizationRole(Connection c,long userId,String role) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("SELECT 1 FROM user_role_assignments WHERE user_id=? " +
                "AND role_code=? AND scope_type='ORGANIZATION' AND department_id IS NULL AND revoked_at IS NULL " +
                "AND assigned_at<=UTC_TIMESTAMP(6) AND (valid_until IS NULL OR valid_until>UTC_TIMESTAMP(6))")){
            ps.setLong(1,userId);ps.setString(2,role);try(ResultSet rs=ps.executeQuery()){return rs.next();}
        }
    }

    private static String userQuery() {
        return """
                SELECT u.user_id,u.home_department_id,d.department_name,u.employee_code,u.full_name,
                       u.email,u.account_status,
                       EXISTS(SELECT 1 FROM user_role_assignments ar WHERE ar.user_id=u.user_id
                         AND ar.role_code='ADMIN' AND ar.scope_type='ORGANIZATION' AND ar.revoked_at IS NULL
                         AND ar.assigned_at<=UTC_TIMESTAMP(6)
                         AND (ar.valid_until IS NULL OR ar.valid_until>UTC_TIMESTAMP(6))) AS administrator,
                       COALESCE(GROUP_CONCAT(DISTINCT r.role_code ORDER BY r.role_code SEPARATOR ', '),'') AS roles
                FROM users u LEFT JOIN departments d ON d.department_id=u.home_department_id
                LEFT JOIN user_role_assignments r ON r.user_id=u.user_id AND r.revoked_at IS NULL
                  AND r.assigned_at<=UTC_TIMESTAMP(6)
                  AND (r.valid_until IS NULL OR r.valid_until>UTC_TIMESTAMP(6))
                WHERE (?='' OR u.full_name LIKE ? OR u.email LIKE ? OR u.employee_code LIKE ?
                       OR d.department_name LIKE ?)
                  AND (?='ALL' OR r.role_code=?) AND (?='ALL' OR u.account_status=?)
                  AND (? IS NULL OR u.home_department_id=?)
                GROUP BY u.user_id ORDER BY u.full_name LIMIT ? OFFSET ?
                """;
    }
    private static void bindUserFilters(PreparedStatement ps,String search,String role,String status,
                                       Long department,int page,int pageSize)throws SQLException{
        bindUserSearchFilters(ps,search,role,status,department);ps.setInt(11,pageSize);ps.setInt(12,(page-1)*pageSize);
    }
    private static void bindUserSearchFilters(PreparedStatement ps,String search,String role,String status,
                                              Long department)throws SQLException{
        String term=search.trim(),pattern="%"+term+"%";
        ps.setString(1,term);for(int i=2;i<=5;i++)ps.setString(i,pattern);
        ps.setString(6,role);ps.setString(7,role);ps.setString(8,status);ps.setString(9,status);
        if(department==null){ps.setNull(10,Types.BIGINT);ps.setNull(11,Types.BIGINT);}
        else{ps.setLong(10,department);ps.setLong(11,department);}
    }
    private static AdminUser readUser(ResultSet rs)throws SQLException{
        long dept=rs.getLong("home_department_id");Long department=rs.wasNull()?null:dept;
        return new AdminUser(rs.getLong("user_id"),department,rs.getString("department_name"),
                rs.getString("employee_code"),rs.getString("full_name"),rs.getString("email"),
                rs.getString("account_status"),rs.getBoolean("administrator"),rs.getString("roles"));
    }
}
