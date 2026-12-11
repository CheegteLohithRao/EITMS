package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.SlaDepartmentPerformance;
import com.eitms.model.SlaPolicyTarget;
import com.eitms.model.SlaPriorityPerformance;
import com.eitms.model.SlaMonthlyTrend;
import com.eitms.model.SlaStatus;
import com.eitms.model.SlaEscalationPolicy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class SlaManagementDao {
    private final DatabaseConnectionProvider connections;

    public SlaManagementDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public List<SlaPolicyTarget> listActivePolicies() throws SQLException {
        String sql = """
                SELECT policy.sla_policy_version_id, policy.policy_code, policy.version_number,
                       policy.description, target.sla_target_id, target.request_type_id,
                       rt.type_name, target.priority_code, target.target_seconds
                FROM sla_policy_versions policy
                JOIN sla_policy_targets target
                  ON target.sla_policy_version_id = policy.sla_policy_version_id
                JOIN ticket_request_types rt ON rt.request_type_id = target.request_type_id
                WHERE (policy.effective_from IS NULL OR policy.effective_from <= UTC_TIMESTAMP(6))
                  AND (policy.effective_until IS NULL OR policy.effective_until > UTC_TIMESTAMP(6))
                  AND rt.is_active = TRUE
                ORDER BY rt.type_name, target.priority_code, policy.version_number DESC
                """;
        List<SlaPolicyTarget> result = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                result.add(new SlaPolicyTarget(
                        rs.getLong("sla_policy_version_id"),
                        rs.getString("policy_code"),
                        rs.getInt("version_number"),
                        rs.getString("description"),
                        rs.getLong("sla_target_id"),
                        rs.getLong("request_type_id"),
                        rs.getString("type_name"),
                        rs.getString("priority_code"),
                        rs.getInt("target_seconds")));
            }
        }
        return List.copyOf(result);
    }

    public void createPolicyVersion(Connection connection, long actorId, String policyCode,
                                    String description, long requestTypeId,
                                    String priorityCode, int targetSeconds,
                                    Instant effectiveFrom) throws SQLException {
        if (targetSeconds <= 0) {
            throw new SQLException("SLA target seconds must be positive.");
        }
        int nextVersion;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COALESCE(MAX(version_number), 0) + 1 FROM sla_policy_versions WHERE policy_code = ?")) {
            ps.setString(1, policyCode);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                nextVersion = rs.getInt(1);
            }
        }
        try (PreparedStatement closePolicy = connection.prepareStatement("""
                UPDATE sla_policy_versions
                SET effective_until = ?
                WHERE policy_code = ?
                  AND (effective_until IS NULL OR effective_until > ?)
                """)) {
            closePolicy.setTimestamp(1, Timestamp.from(effectiveFrom));
            closePolicy.setString(2, policyCode);
            closePolicy.setTimestamp(3, Timestamp.from(effectiveFrom));
            closePolicy.executeUpdate();
        }
        long policyVersionId;
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO sla_policy_versions
                    (policy_code, version_number, description, clock_start_event,
                     is_demonstration, effective_from, created_by_user_id)
                VALUES (?, ?, ?, 'TICKET_SUBMITTED', FALSE, ?, ?)
                """, PreparedStatement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, policyCode);
            ps.setInt(2, nextVersion);
            ps.setString(3, description);
            ps.setTimestamp(4, Timestamp.from(effectiveFrom));
            ps.setLong(5, actorId);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) {
                    throw new SQLException("Policy version ID was not returned.");
                }
                policyVersionId = rs.getLong(1);
            }
        }
        long sourcePolicyVersionId = 0;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT sla_policy_version_id FROM sla_policy_versions "
                + "WHERE policy_code = ? AND version_number = ?")) {
            ps.setString(1, policyCode);
            ps.setInt(2, nextVersion - 1);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    sourcePolicyVersionId = rs.getLong(1);
                }
            }
        }
        if (sourcePolicyVersionId > 0) {
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO sla_policy_targets
                        (sla_policy_version_id, request_type_id, priority_code, target_seconds)
                    SELECT ?, request_type_id, priority_code,
                           CASE WHEN request_type_id = ? AND priority_code = ?
                                THEN ? ELSE target_seconds END
                    FROM sla_policy_targets
                    WHERE sla_policy_version_id = ?
                    """)) {
                ps.setLong(1, policyVersionId);
                ps.setLong(2, requestTypeId);
                ps.setString(3, priorityCode);
                ps.setInt(4, targetSeconds);
                ps.setLong(5, sourcePolicyVersionId);
                ps.executeUpdate();
            }
            try (PreparedStatement ensure = connection.prepareStatement("""
                    INSERT INTO sla_policy_targets
                        (sla_policy_version_id, request_type_id, priority_code, target_seconds)
                    SELECT ?, ?, ?, ?
                    WHERE NOT EXISTS (
                        SELECT 1 FROM sla_policy_targets
                        WHERE sla_policy_version_id = ?
                          AND request_type_id = ? AND priority_code = ?
                    )
                    """)) {
                ensure.setLong(1, policyVersionId);
                ensure.setLong(2, requestTypeId);
                ensure.setString(3, priorityCode);
                ensure.setInt(4, targetSeconds);
                ensure.setLong(5, policyVersionId);
                ensure.setLong(6, requestTypeId);
                ensure.setString(7, priorityCode);
                ensure.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO sla_policy_targets
                        (sla_policy_version_id, request_type_id, priority_code, target_seconds)
                    VALUES (?, ?, ?, ?)
                    """)) {
                ps.setLong(1, policyVersionId);
                ps.setLong(2, requestTypeId);
                ps.setString(3, priorityCode);
                ps.setInt(4, targetSeconds);
                ps.executeUpdate();
            }
        }
    }

    public SlaStatus loadTicketSla(Connection connection, long ticketId) throws SQLException {
        String sql = """
                SELECT snap.target_seconds, snap.captured_at,
                       dl.original_base_deadline_at, dl.effective_deadline_at
                FROM ticket_sla_snapshots snap
                JOIN ticket_sla_deadlines dl ON dl.ticket_id = snap.ticket_id
                WHERE snap.ticket_id = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, ticketId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new SlaStatus(ticketId, null, null, null, null,
                            null, null, null, false, 0, "NOT_CONFIGURED");
                }
                Timestamp start = rs.getTimestamp("captured_at");
                int target = rs.getInt("target_seconds");
                Timestamp original = rs.getTimestamp("original_base_deadline_at");
                Timestamp effective = rs.getTimestamp("effective_deadline_at");
                SlaStatus status = SlaStatus.calculate(
                        ticketId, start, target, effective, Instant.now());
                return new SlaStatus(ticketId, start, target, original, effective,
                        status.remainingSeconds(), status.elapsedSeconds(),
                        status.overdueSeconds(), status.breached(),
                        status.consumedPercent(), status.state());
            }
        }
    }

    public SlaStatus loadTicketSla(long ticketId) throws SQLException {
        try (Connection connection = connections.getConnection()) {
            return loadTicketSla(connection, ticketId);
        }
    }

    public void adjustDeadline(Connection connection, long ticketId, long actorId,
                               int adjustmentSeconds, String reason, Instant appliedAt)
            throws SQLException {
        if (adjustmentSeconds <= 0) {
            throw new SQLException("SLA adjustment seconds must be positive.");
        }
        if (reason == null || reason.isBlank()) {
            throw new SQLException("An SLA adjustment reason is required.");
        }
        String idempotencyKey = java.util.UUID.randomUUID().toString();
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO ticket_sla_adjustments
                    (ticket_id, interruption_id, adjustment_type, idempotency_key,
                     adjustment_seconds, adjustment_reason, applied_by_user_id, applied_at)
                VALUES (?, NULL, 'REOPEN_POLICY', ?, ?, ?, ?, ?)
                """)) {
            ps.setLong(1, ticketId);
            ps.setString(2, idempotencyKey);
            ps.setInt(3, adjustmentSeconds);
            ps.setString(4, reason.trim());
            ps.setLong(5, actorId);
            ps.setTimestamp(6, Timestamp.from(appliedAt));
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement("""
                UPDATE ticket_sla_deadlines
                SET effective_deadline_at =
                        DATE_ADD(effective_deadline_at, INTERVAL ? SECOND),
                    cumulative_adjustment_seconds = cumulative_adjustment_seconds + ?,
                    recalculated_at = ?
                WHERE ticket_id = ?
                """)) {
            ps.setInt(1, adjustmentSeconds);
            ps.setInt(2, adjustmentSeconds);
            ps.setTimestamp(3, Timestamp.from(appliedAt));
            ps.setLong(4, ticketId);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("The ticket SLA deadline snapshot was not found.");
            }
        }
    }

    public List<SlaDepartmentPerformance> departmentPerformance() throws SQLException {
        String sql = """
                SELECT d.department_id, d.department_name,
                       SUM(t.current_status = 'CLOSED') AS resolved_count,
                       SUM(dl.effective_deadline_at < UTC_TIMESTAMP(6)
                           AND t.current_status NOT IN ('CLOSED','REJECTED')) AS breach_count,
                       SUM(t.current_status NOT IN ('CLOSED','REJECTED')
                           AND dl.effective_deadline_at >= UTC_TIMESTAMP(6)
                           AND TIMESTAMPDIFF(SECOND, UTC_TIMESTAMP(6),
                               dl.effective_deadline_at) <= 86400) AS approaching_count,
                       COALESCE(AVG(CASE WHEN t.current_status = 'CLOSED'
                           THEN TIMESTAMPDIFF(SECOND, snap.captured_at, t.updated_at) END), 0)
                           AS average_resolution_seconds
                FROM departments d
                JOIN tickets t ON t.receiving_department_id = d.department_id
                LEFT JOIN ticket_sla_deadlines dl ON dl.ticket_id = t.ticket_id
                LEFT JOIN ticket_sla_snapshots snap ON snap.ticket_id = t.ticket_id
                GROUP BY d.department_id, d.department_name
                ORDER BY d.department_name
                """;
        List<SlaDepartmentPerformance> result = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new SlaDepartmentPerformance(
                        rs.getLong("department_id"),
                        rs.getString("department_name"),
                        rs.getLong("resolved_count"),
                        rs.getLong("breach_count"),
                        rs.getLong("approaching_count"),
                        rs.getLong("average_resolution_seconds")));
            }
        }
        return List.copyOf(result);
    }

    public List<SlaPriorityPerformance> priorityPerformance() throws SQLException {
        String sql = """
                SELECT t.priority_code,
                       COUNT(*) AS ticket_count,
                       SUM(t.current_status = 'CLOSED') AS resolved_count,
                       SUM(t.current_status NOT IN ('CLOSED','REJECTED')
                           AND dl.effective_deadline_at < UTC_TIMESTAMP(6)) AS breach_count
                FROM tickets t
                LEFT JOIN ticket_sla_deadlines dl ON dl.ticket_id = t.ticket_id
                GROUP BY t.priority_code
                ORDER BY FIELD(t.priority_code, 'P1','P2','P3','P4')
                """;
        List<SlaPriorityPerformance> result = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new SlaPriorityPerformance(
                        rs.getString("priority_code"),
                        rs.getLong("ticket_count"),
                        rs.getLong("resolved_count"),
                        rs.getLong("breach_count")));
            }
        }
        return List.copyOf(result);
    }

    public List<SlaMonthlyTrend> monthlyTrends() throws SQLException {
        String sql = """
                SELECT DATE_FORMAT(COALESCE(t.first_submitted_at, t.created_at), '%Y-%m') AS month_value,
                       COUNT(*) AS ticket_count,
                       SUM(t.current_status = 'CLOSED') AS resolved_count,
                       SUM(t.current_status NOT IN ('CLOSED','REJECTED')
                           AND dl.effective_deadline_at < UTC_TIMESTAMP(6)) AS breach_count
                FROM tickets t
                LEFT JOIN ticket_sla_deadlines dl ON dl.ticket_id = t.ticket_id
                GROUP BY month_value
                ORDER BY month_value DESC
                LIMIT 24
                """;
        List<SlaMonthlyTrend> result = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new SlaMonthlyTrend(
                        rs.getString("month_value"),
                        rs.getLong("ticket_count"),
                        rs.getLong("resolved_count"),
                        rs.getLong("breach_count")));
            }
        }
        return List.copyOf(result);
    }

    public void evaluateNotifications() throws SQLException {
        SlaEscalationPolicy policy=escalationPolicy();
        List<Long> ids=new ArrayList<>();
        try(Connection c=connections.getConnection();PreparedStatement p=c.prepareStatement(
                "SELECT ticket_id FROM ticket_sla_deadlines ORDER BY ticket_id");ResultSet r=p.executeQuery()){
            while(r.next())ids.add(r.getLong(1));
        }
        for(long id:ids) evaluateTicketNotifications(id,policy);
    }

    /** A MySQL advisory lock prevents overlapping workers across JVMs and survives retries safely. */
    public void processScheduledNotifications()throws SQLException{
        try(Connection c=connections.getConnection()){
            boolean acquired=false;
            try(PreparedStatement p=c.prepareStatement("SELECT GET_LOCK('eitms_sla_notification_worker',0)")){
                try(ResultSet r=p.executeQuery()){acquired=r.next()&&r.getInt(1)==1;}
            }
            if(!acquired)return;
            try{evaluateNotifications();}
            finally{try(PreparedStatement p=c.prepareStatement("SELECT RELEASE_LOCK('eitms_sla_notification_worker')")){
                p.executeQuery().close();}}
        }
    }

    /** Serializes retries for one ticket; the ticket lock and notification writes commit together. */
    private void evaluateTicketNotifications(long ticketId,SlaEscalationPolicy policy)throws SQLException{
        try(Connection c=connections.getConnection()){
            c.setAutoCommit(false);
            try(PreparedStatement lock=c.prepareStatement("SELECT ticket_id FROM tickets WHERE ticket_id=? FOR UPDATE")){
                lock.setLong(1,ticketId);try(ResultSet r=lock.executeQuery()){if(!r.next()){c.rollback();return;}}
            }
            String sql="""
                SELECT t.ticket_number,t.requester_user_id,t.receiving_department_id,t.priority_code,
                       t.current_status,snap.target_seconds,snap.captured_at,dl.effective_deadline_at,
                       ta.assignee_user_id
                FROM tickets t JOIN ticket_sla_snapshots snap ON snap.ticket_id=t.ticket_id
                JOIN ticket_sla_deadlines dl ON dl.ticket_id=t.ticket_id
                LEFT JOIN ticket_assignments ta ON ta.ticket_id=t.ticket_id AND ta.ended_at IS NULL
                WHERE t.ticket_id=? AND t.current_status NOT IN ('CLOSED','REJECTED')
                """;
            try(PreparedStatement p=c.prepareStatement(sql)){p.setLong(1,ticketId);try(ResultSet r=p.executeQuery()){
                if(r.next()){
                    Timestamp start=r.getTimestamp("captured_at"),deadline=r.getTimestamp("effective_deadline_at");
                    int target=r.getInt("target_seconds");
                    SlaStatus status=SlaStatus.calculate(ticketId,start,target,deadline,Instant.now());
                    if(status.consumedPercent()>=policy.warningPercent()){
                        String threshold=status.breached()?"SLA_BREACH":status.consumedPercent()>=policy.criticalPercent()?"SLA_90_PERCENT":"SLA_75_PERCENT";
                        long assignee=r.getLong("assignee_user_id");if(r.wasNull())assignee=0;
                        notifyOnce(c,ticketId,threshold,status,r.getLong("requester_user_id"),assignee,
                                r.getLong("receiving_department_id"),r.getString("ticket_number"));
                        if(status.breached()) escalateOnce(c,ticketId,r.getString("ticket_number"),
                                r.getString("priority_code"),r.getLong("receiving_department_id"),
                                r.getLong("requester_user_id"),assignee,status,policy);
                    }
                }
            }}
            c.commit();
        }catch(SQLException|RuntimeException ex){throw ex;}
    }

    private void notifyOnce(Connection connection, long ticketId, String threshold,
                            SlaStatus status, long requesterId, long assigneeId,
                            long receivingDepartmentId, String ticketNumber)
            throws SQLException {
        try (PreparedStatement check = connection.prepareStatement("""
                SELECT 1 FROM notifications
                WHERE ticket_id = ? AND notification_type = ?
                LIMIT 1
                """)) {
            check.setLong(1, ticketId);
            check.setString(2, threshold);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) {
                    return;
                }
            }
        }
        Long hodId = findActiveHod(connection, receivingDepartmentId);
        String title = switch (threshold) {
            case "SLA_BREACH" -> "SLA breach";
            case "SLA_90_PERCENT" -> "SLA 90% consumed";
            default -> "SLA 75% consumed";
        };
        String message = "Ticket " + ticketNumber + " has " + threshold.toLowerCase().replace('_', ' ')
                + ". Remaining: " + status.remainingSeconds() + " seconds.";
        insertNotification(connection, requesterId, ticketId, threshold, title, message);
        if (assigneeId > 0) {
            insertNotification(connection, assigneeId, ticketId, threshold, title, message);
        }
        if (hodId != null) {
            insertNotification(connection, hodId, ticketId, threshold, title, message);
        }
    }

    private void escalateOnce(Connection c,long ticketId,String number,String priority,long department,
                              long requester,long assignee,SlaStatus status,SlaEscalationPolicy policy)throws SQLException{
        Long hod=findActiveHod(c,department);
        String type="SLA_ESCALATION_"+priority;
        if(notificationExists(c,ticketId,type))return;
        String title="SLA escalation: "+priority+" overdue";
        String message="Ticket "+number+" is overdue by "+status.overdueSeconds()+" seconds.";
        insertNotification(c,requester,ticketId,type,title,message);
        if(assignee>0)insertNotification(c,assignee,ticketId,type,title,message);
        if(hod!=null)insertNotification(c,hod,ticketId,type,title,message);
        if("P1".equals(priority)&&policy.notifyAdminsForCritical()){
            for(long admin:activeAdmins(c))insertNotification(c,admin,ticketId,"SLA_CRITICAL_ADMIN_ESCALATION",
                    "Critical ticket overdue",message);
        }
    }

    public SlaEscalationPolicy escalationPolicy()throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement p=c.prepareStatement("SELECT "+
                "COALESCE(JSON_VALUE(setting_value,'$.warningPercent'),75),"+
                "COALESCE(JSON_VALUE(setting_value,'$.criticalPercent'),90),"+
                "COALESCE(JSON_VALUE(setting_value,'$.notifyAdminsForCritical'),true) "+
                "FROM system_settings WHERE setting_key='sla_escalation_policy'" );ResultSet r=p.executeQuery()){
            if(!r.next())return new SlaEscalationPolicy(75,90,true);
            return new SlaEscalationPolicy(r.getInt(1),r.getInt(2),r.getBoolean(3));
        }
    }

    public void saveEscalationPolicy(long actorId,int warning,int critical,boolean notifyAdmins)throws SQLException{
        if(warning<1||warning>=critical||critical>99)throw new SQLException("Escalation thresholds must be ordered percentages from 1 to 99.");
        try(Connection c=connections.getConnection()){
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("INSERT INTO system_settings(setting_key,setting_value,description,updated_by_user_id) "+
                    "VALUES('sla_escalation_policy',JSON_OBJECT('warningPercent',?,'criticalPercent',?,'notifyAdminsForCritical',?),"+
                    "'SLA notification and escalation thresholds',?) ON DUPLICATE KEY UPDATE setting_value=VALUES(setting_value),"+
                    "updated_by_user_id=VALUES(updated_by_user_id)")){
                p.setInt(1,warning);p.setInt(2,critical);p.setBoolean(3,notifyAdmins);p.setLong(4,actorId);p.executeUpdate();
            }
            try(PreparedStatement p=c.prepareStatement("INSERT INTO system_audit_events(actor_user_id,event_code,entity_type,previous_value,new_value,remarks) "+
                    "VALUES(?,'SLA_ESCALATION_POLICY_UPDATED','SYSTEM_SETTING',NULL,JSON_OBJECT('warningPercent',?,'criticalPercent',?,'notifyAdminsForCritical',?),"+
                    "'Administrator updated SLA escalation thresholds')")){
                p.setLong(1,actorId);p.setInt(2,warning);p.setInt(3,critical);p.setBoolean(4,notifyAdmins);p.executeUpdate();
            }
            c.commit();
        }
    }

    private boolean notificationExists(Connection c,long ticket,String type)throws SQLException{
        try(PreparedStatement p=c.prepareStatement("SELECT 1 FROM notifications WHERE ticket_id=? AND notification_type=? LIMIT 1")){
            p.setLong(1,ticket);p.setString(2,type);try(ResultSet r=p.executeQuery()){return r.next();}}
    }
    private List<Long> activeAdmins(Connection c)throws SQLException{
        List<Long> ids=new ArrayList<>();String sql="""
            SELECT DISTINCT u.user_id FROM users u JOIN user_role_assignments r ON r.user_id=u.user_id
            WHERE u.account_status='ACTIVE' AND r.role_code='ADMIN' AND r.scope_type='ORGANIZATION'
              AND r.revoked_at IS NULL AND r.assigned_at<=UTC_TIMESTAMP(6)
              AND (r.valid_until IS NULL OR r.valid_until>UTC_TIMESTAMP(6))
            """;
        try(PreparedStatement p=c.prepareStatement(sql);ResultSet r=p.executeQuery()){while(r.next())ids.add(r.getLong(1));}
        return ids;
    }

    private Long findActiveHod(Connection connection, long departmentId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                SELECT ura.user_id
                FROM user_role_assignments ura
                JOIN users u ON u.user_id = ura.user_id
                WHERE ura.role_code = 'HOD'
                  AND ura.scope_type = 'DEPARTMENT'
                  AND ura.department_id = ?
                  AND ura.revoked_at IS NULL
                  AND u.account_status = 'ACTIVE'
                  AND (ura.valid_until IS NULL OR ura.valid_until > UTC_TIMESTAMP(6))
                LIMIT 2
                """)) {
            ps.setLong(1, departmentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                long hodId = rs.getLong(1);
                return rs.next() ? null : hodId;
            }
        }
    }

    private void insertNotification(Connection connection, long recipientId, long ticketId,
                                    String type, String title, String message)
            throws SQLException {
        if (recipientId <= 0) {
            return;
        }
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO notifications
                    (recipient_user_id, ticket_id, notification_type, title, message)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            ps.setLong(1, recipientId);
            ps.setLong(2, ticketId);
            ps.setString(3, type);
            ps.setString(4, title);
            ps.setString(5, message);
            ps.executeUpdate();
        }
    }
}
