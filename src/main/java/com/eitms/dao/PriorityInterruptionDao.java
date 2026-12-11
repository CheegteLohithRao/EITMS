package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.InterruptionSummary;
import com.eitms.model.TechnicianWorkload;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class PriorityInterruptionDao {
    private final DatabaseConnectionProvider connections;

    public PriorityInterruptionDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public List<TechnicianWorkload> workload(Set<Long> departments) throws SQLException {
        if (departments.isEmpty()) return List.of();
        String marks = String.join(",", java.util.Collections.nCopies(departments.size(), "?"));
        String sql = """
                SELECT u.user_id, u.full_name,
                       COUNT(DISTINCT CASE WHEN a.ended_at IS NULL
                           AND t.current_status IN ('ASSIGNED','IN_PROGRESS','ON_HOLD','REOPENED')
                           THEN t.ticket_id END) AS active_count,
                       COUNT(DISTINCT CASE WHEN a.ended_at IS NULL AND t.priority_code='P1'
                           AND t.current_status IN ('ASSIGNED','IN_PROGRESS','ON_HOLD','REOPENED')
                           THEN t.ticket_id END) AS p1_count,
                       COUNT(DISTINCT CASE WHEN a.ended_at IS NULL AND t.priority_code='P2'
                           AND t.current_status IN ('ASSIGNED','IN_PROGRESS','ON_HOLD','REOPENED')
                           THEN t.ticket_id END) AS p2_count,
                       (SELECT COUNT(*) FROM ticket_interruptions i
                        WHERE i.technician_user_id=u.user_id AND i.department_id=r.department_id
                          AND i.interruption_status='ACTIVE') AS interrupted_count,
                       COUNT(DISTINCT CASE WHEN EXISTS (
                           SELECT 1 FROM ticket_resolutions resolved
                           WHERE resolved.ticket_id=t.ticket_id AND resolved.assignment_id=a.assignment_id
                       ) THEN t.ticket_id END) AS completed_count
                FROM users u
                JOIN user_role_assignments r ON r.user_id=u.user_id
                  AND r.role_code='TECHNICIAN' AND r.scope_type='DEPARTMENT'
                  AND r.revoked_at IS NULL AND r.assigned_at<=UTC_TIMESTAMP(6)
                  AND (r.valid_until IS NULL OR r.valid_until>UTC_TIMESTAMP(6))
                LEFT JOIN ticket_assignments a ON a.assignee_user_id=u.user_id
                  AND a.department_id=r.department_id
                LEFT JOIN tickets t ON t.ticket_id=a.ticket_id
                WHERE r.department_id IN (%s) AND u.account_status='ACTIVE'
                GROUP BY u.user_id,u.full_name ORDER BY u.full_name
                """.formatted(marks);
        List<TechnicianWorkload> result = new ArrayList<>();
        try (Connection c=connections.getConnection(); PreparedStatement ps=c.prepareStatement(sql)) {
            int n=1; for (long id: departments.stream().sorted().toList()) ps.setLong(n++, id);
            try (ResultSet rs=ps.executeQuery()) {
                while (rs.next()) result.add(new TechnicianWorkload(rs.getLong("user_id"),
                        rs.getString("full_name"), rs.getLong("active_count"),
                        rs.getLong("p1_count"), rs.getLong("p2_count"),
                        rs.getLong("interrupted_count"), rs.getLong("completed_count")));
            }
        }
        return List.copyOf(result);
    }

    public List<WorkloadTicket> activeWorkTickets(Set<Long> departments) throws SQLException {
        if(departments.isEmpty())return List.of();
        String marks=String.join(",",java.util.Collections.nCopies(departments.size(),"?"));
        String sql="""
                SELECT t.ticket_id,t.ticket_number,t.priority_code,t.current_status,
                       a.assignee_user_id,u.full_name,t.receiving_department_id
                FROM ticket_assignments a JOIN tickets t ON t.ticket_id=a.ticket_id
                JOIN users u ON u.user_id=a.assignee_user_id
                WHERE a.ended_at IS NULL AND a.department_id IN (%s)
                  AND t.current_status IN ('IN_PROGRESS','ASSIGNED','ON_HOLD')
                  AND EXISTS (SELECT 1 FROM user_role_assignments worker_role
                      WHERE worker_role.user_id=a.assignee_user_id
                        AND worker_role.role_code='TECHNICIAN'
                        AND worker_role.scope_type='DEPARTMENT'
                        AND worker_role.department_id=a.department_id
                        AND worker_role.revoked_at IS NULL
                        AND worker_role.assigned_at<=UTC_TIMESTAMP(6)
                        AND (worker_role.valid_until IS NULL OR worker_role.valid_until>UTC_TIMESTAMP(6)))
                ORDER BY FIELD(t.priority_code,'P1','P2','P3','P4'),u.full_name,t.ticket_number
                """.formatted(marks);
        List<WorkloadTicket> rows=new ArrayList<>();
        try(Connection c=connections.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            int n=1;for(long id:departments.stream().sorted().toList())ps.setLong(n++,id);
            try(ResultSet rs=ps.executeQuery()){while(rs.next())rows.add(new WorkloadTicket(
                    rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),
                    rs.getLong(5),rs.getString(6),rs.getLong(7)));}
        }
        return List.copyOf(rows);
    }

    public List<WorkloadTicket> interruptiblePriorityTickets(Set<Long> departments)
            throws SQLException {
        if(departments.isEmpty())return List.of();
        String marks=String.join(",",java.util.Collections.nCopies(departments.size(),"?"));
        String sql="""
                SELECT t.ticket_id,t.ticket_number,t.priority_code,t.current_status,
                       COALESCE(a.assignee_user_id,0),COALESCE(u.full_name,''),t.receiving_department_id
                FROM tickets t LEFT JOIN ticket_assignments a ON a.ticket_id=t.ticket_id AND a.ended_at IS NULL
                LEFT JOIN users u ON u.user_id=a.assignee_user_id
                WHERE t.receiving_department_id IN (%s)
                  AND t.current_status IN ('APPROVED','ASSIGNED')
                ORDER BY FIELD(t.priority_code,'P1','P2','P3','P4'),t.created_at
                """.formatted(marks);
        List<WorkloadTicket> rows=new ArrayList<>();
        try(Connection c=connections.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            int n=1;for(long id:departments.stream().sorted().toList())ps.setLong(n++,id);
            try(ResultSet rs=ps.executeQuery()){while(rs.next())rows.add(new WorkloadTicket(
                    rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),
                    rs.getLong(5),rs.getString(6),rs.getLong(7)));}
        }
        return List.copyOf(rows);
    }

    public List<WorkloadTicket> completedWorkTickets(Set<Long> departments)throws SQLException{
        if(departments.isEmpty())return List.of();
        String marks=String.join(",",java.util.Collections.nCopies(departments.size(),"?"));
        String sql="""
                SELECT t.ticket_id,t.ticket_number,t.priority_code,t.current_status,
                       a.assignee_user_id,u.full_name,t.receiving_department_id
                FROM ticket_assignments a JOIN tickets t ON t.ticket_id=a.ticket_id
                JOIN users u ON u.user_id=a.assignee_user_id
                WHERE a.department_id IN (%s) AND EXISTS (
                    SELECT 1 FROM ticket_resolutions resolved
                    WHERE resolved.ticket_id=t.ticket_id AND resolved.assignment_id=a.assignment_id
                )
                ORDER BY t.updated_at DESC,t.ticket_id DESC LIMIT 50
                """.formatted(marks);
        List<WorkloadTicket> rows=new ArrayList<>();
        try(Connection c=connections.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            int n=1;for(long id:departments.stream().sorted().toList())ps.setLong(n++,id);
            try(ResultSet rs=ps.executeQuery()){while(rs.next())rows.add(new WorkloadTicket(
                    rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getLong(5),rs.getString(6),rs.getLong(7)));}
        }
        return List.copyOf(rows);
    }

    public List<InterruptionSummary> interruptions(Set<Long> departments, Long technicianId)
            throws SQLException {
        if (departments.isEmpty()) return List.of();
        String marks=String.join(",", java.util.Collections.nCopies(departments.size(), "?"));
        String sql="""
                SELECT i.interruption_id,i.paused_ticket_id,paused.ticket_number AS paused_number,
                       paused.priority_code AS paused_priority,i.higher_priority_ticket_id,
                       urgent.ticket_number AS urgent_number,urgent.priority_code AS urgent_priority,
                       i.technician_user_id,u.full_name,i.interruption_reason,
                       i.interruption_started_at,i.higher_priority_resolved_at,
                       i.actual_resumption_at,i.interruption_status
                FROM ticket_interruptions i
                JOIN tickets paused ON paused.ticket_id=i.paused_ticket_id
                JOIN tickets urgent ON urgent.ticket_id=i.higher_priority_ticket_id
                JOIN users u ON u.user_id=i.technician_user_id
                WHERE i.department_id IN (%s) %s
                ORDER BY (i.interruption_status='ACTIVE') DESC,
                         i.interruption_started_at DESC,i.interruption_id DESC
                LIMIT 100
                """.formatted(marks, technicianId == null ? "" : "AND i.technician_user_id=?");
        List<InterruptionSummary> result=new ArrayList<>();
        try(Connection c=connections.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            int n=1;for(long id:departments.stream().sorted().toList())ps.setLong(n++,id);
            if(technicianId!=null)ps.setLong(n,technicianId);
            try(ResultSet rs=ps.executeQuery()){
                while(rs.next()) result.add(new InterruptionSummary(rs.getLong("interruption_id"),
                        rs.getLong("paused_ticket_id"),rs.getString("paused_number"),rs.getString("paused_priority"),
                        rs.getLong("higher_priority_ticket_id"),rs.getString("urgent_number"),rs.getString("urgent_priority"),
                        rs.getLong("technician_user_id"),rs.getString("full_name"),rs.getString("interruption_reason"),
                        rs.getTimestamp("interruption_started_at"),rs.getTimestamp("higher_priority_resolved_at"),
                        rs.getTimestamp("actual_resumption_at"),rs.getString("interruption_status")));
            }
        }
        return List.copyOf(result);
    }

    public Candidate lockCandidate(Connection c,long ticketId) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("""
                SELECT t.ticket_id,t.ticket_number,t.receiving_department_id,t.requester_user_id,
                       t.current_status,t.priority_code,p.priority_rank
                FROM tickets t JOIN ticket_priorities p ON p.priority_code=t.priority_code
                WHERE t.ticket_id=? FOR UPDATE
                """)){
            ps.setLong(1,ticketId);try(ResultSet rs=ps.executeQuery()){
                return rs.next()?new Candidate(rs.getLong(1),rs.getString(2),rs.getLong(3),
                        rs.getLong(4),rs.getString(5),rs.getString(6),rs.getInt(7)):null;
            }
        }
    }

    public ActiveAssignment lockActiveAssignment(Connection c,long ticketId) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("""
                SELECT a.assignment_id,a.assignee_user_id,a.assigned_by_user_id,a.department_id,
                       a.assignee_role_assignment_id,a.assigning_role_assignment_id
                FROM ticket_assignments a WHERE a.ticket_id=? AND a.ended_at IS NULL FOR UPDATE
                """)){
            ps.setLong(1,ticketId);try(ResultSet rs=ps.executeQuery()){
                return rs.next()?new ActiveAssignment(rs.getLong(1),rs.getLong(2),rs.getLong(3),
                        rs.getLong(4),rs.getLong(5),rs.getLong(6)):null;
            }
        }
    }

    public boolean interruptionPolicyAllows(Connection c,int pausedRank,int priorityRank)
            throws SQLException {
        boolean enabled=true; int gap=1;
        try(PreparedStatement ps=c.prepareStatement("""
                SELECT JSON_UNQUOTE(JSON_EXTRACT(setting_value,'$.enabled')) AS enabled,
                       JSON_UNQUOTE(JSON_EXTRACT(setting_value,'$.minimum_rank_gap')) AS rank_gap
                FROM system_settings WHERE setting_key='priority_interruption_policy'
                """ );ResultSet rs=ps.executeQuery()){
            if(rs.next()){
                String e=rs.getString("enabled"); if(e!=null) enabled=Boolean.parseBoolean(e);
                String g=rs.getString("rank_gap"); if(g!=null)try{gap=Integer.parseInt(g);}catch(NumberFormatException ex){throw new SQLException("Invalid priority interruption policy setting.",ex);}
            }
        }
        return PriorityInterruptionPolicy.allows(enabled,gap,pausedRank,priorityRank);
    }

    public PriorityInterruptionPolicy readPolicy() throws SQLException {
        try(Connection c=connections.getConnection()) { return readPolicy(c); }
    }

    public PriorityInterruptionPolicy readPolicy(Connection c) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("""
                SELECT JSON_UNQUOTE(JSON_EXTRACT(setting_value,'$.enabled')) AS enabled,
                       JSON_UNQUOTE(JSON_EXTRACT(setting_value,'$.minimum_rank_gap')) AS rank_gap
                FROM system_settings WHERE setting_key='priority_interruption_policy'
                """ );ResultSet rs=ps.executeQuery()){
            if(!rs.next())return new PriorityInterruptionPolicy(true,1);
            String enabled=rs.getString("enabled"),gap=rs.getString("rank_gap");
            return new PriorityInterruptionPolicy(enabled==null||Boolean.parseBoolean(enabled),
                    gap==null?1:Integer.parseInt(gap));
        }catch(NumberFormatException ex){throw new SQLException("Invalid priority interruption policy setting.",ex);}
    }

    public void savePolicy(Connection c,boolean enabled,int minimumRankGap,long actorId)
            throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("""
                INSERT INTO system_settings(setting_key,setting_value,description,updated_by_user_id)
                VALUES('priority_interruption_policy',JSON_OBJECT('enabled',?,'minimum_rank_gap',?),
                       'Controls HoD-authorized priority interruption eligibility.',?)
                ON DUPLICATE KEY UPDATE setting_value=VALUES(setting_value),
                    description=VALUES(description),updated_by_user_id=VALUES(updated_by_user_id)
                """)){ps.setBoolean(1,enabled);ps.setInt(2,minimumRankGap);ps.setLong(3,actorId);ps.executeUpdate();}
    }

    public void auditPolicyChange(Connection c,long actorId,PriorityInterruptionPolicy before,
                                  boolean enabled,int gap,Instant at)throws SQLException{
        try(PreparedStatement ps=c.prepareStatement("""
                INSERT INTO system_audit_events
                    (actor_user_id,event_code,entity_type,entity_id,previous_value,new_value,remarks,happened_at)
                VALUES(?,'PRIORITY_INTERRUPTION_POLICY_UPDATED','SYSTEM_SETTING',NULL,
                       JSON_OBJECT('enabled',?,'minimum_rank_gap',?),
                       JSON_OBJECT('enabled',?,'minimum_rank_gap',?),
                       'Administrator updated the priority interruption policy.',?)
                """)){ps.setLong(1,actorId);ps.setBoolean(2,before.enabled());ps.setInt(3,before.minimumRankGap());
            ps.setBoolean(4,enabled);ps.setInt(5,gap);ps.setTimestamp(6,Timestamp.from(at));ps.executeUpdate();}
    }

    public long insertInterruption(Connection c,long pausedId,long higherId,long departmentId,
                                   long techId,long hodId,String reason,Instant now) throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("""
                INSERT INTO ticket_interruptions
                    (paused_ticket_id,higher_priority_ticket_id,department_id,technician_user_id,
                     authorizing_hod_user_id,interruption_reason,authorized_at,interruption_started_at)
                VALUES (?,?,?,?,?,?,?,?)
                """,PreparedStatement.RETURN_GENERATED_KEYS)){
            ps.setLong(1,pausedId);ps.setLong(2,higherId);ps.setLong(3,departmentId);
            ps.setLong(4,techId);ps.setLong(5,hodId);ps.setString(6,reason);
            ps.setTimestamp(7,Timestamp.from(now));ps.setTimestamp(8,Timestamp.from(now));ps.executeUpdate();
            try(ResultSet rs=ps.getGeneratedKeys()){if(!rs.next())throw new SQLException("Interruption ID missing.");return rs.getLong(1);}
        }
    }

    public void recordHigherTicketResolved(Connection c,long higherTicketId,long technicianId,Instant at)
            throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("""
                UPDATE ticket_interruptions SET higher_priority_resolved_at=?
                WHERE higher_priority_ticket_id=? AND technician_user_id=?
                  AND interruption_status='ACTIVE' AND higher_priority_resolved_at IS NULL
                """)){ps.setTimestamp(1,Timestamp.from(at));ps.setLong(2,higherTicketId);ps.setLong(3,technicianId);ps.executeUpdate();}
    }

    public InterruptionToResume lockInterruptionForResume(Connection c,long pausedTicketId,long techId)
            throws SQLException {
        try(PreparedStatement ps=c.prepareStatement("""
                SELECT interruption_id,paused_ticket_id,higher_priority_ticket_id,higher_priority_resolved_at,
                       interruption_started_at,department_id,interruption_reason
                FROM ticket_interruptions WHERE paused_ticket_id=? AND technician_user_id=?
                  AND interruption_status='ACTIVE' FOR UPDATE
                """)){ps.setLong(1,pausedTicketId);ps.setLong(2,techId);try(ResultSet rs=ps.executeQuery()){
            return rs.next()?new InterruptionToResume(rs.getLong(1),rs.getLong(2),rs.getLong(3),
                    rs.getTimestamp(4)==null?null:rs.getTimestamp(4).toInstant(),
                    rs.getTimestamp(5).toInstant(),rs.getLong(6),rs.getString(7)):null;
        }}
    }

    public Long findActiveHigherTicket(long pausedTicketId,long techId)throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement ps=c.prepareStatement("""
                SELECT higher_priority_ticket_id FROM ticket_interruptions
                WHERE paused_ticket_id=? AND technician_user_id=? AND interruption_status='ACTIVE'
                """)){ps.setLong(1,pausedTicketId);ps.setLong(2,techId);try(ResultSet rs=ps.executeQuery()){
            return rs.next()?rs.getLong(1):null;
        }}
    }

    public boolean hasActiveInterruption(Connection c,long pausedTicketId,long technicianId)
            throws SQLException{
        try(PreparedStatement ps=c.prepareStatement("""
                SELECT 1 FROM ticket_interruptions WHERE paused_ticket_id=?
                  AND technician_user_id=? AND interruption_status='ACTIVE' LIMIT 1
                """)){ps.setLong(1,pausedTicketId);ps.setLong(2,technicianId);try(ResultSet rs=ps.executeQuery()){return rs.next();}}
    }

    public boolean hasActiveInterruption(long pausedTicketId)throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement ps=c.prepareStatement("""
                SELECT 1 FROM ticket_interruptions WHERE paused_ticket_id=?
                  AND interruption_status='ACTIVE' LIMIT 1
                """)){ps.setLong(1,pausedTicketId);try(ResultSet rs=ps.executeQuery()){return rs.next();}}
    }

    public void completeInterruption(Connection c,InterruptionToResume i,Instant resumedAt,
                                     long actorId,String delayReason) throws SQLException {
        long seconds=PriorityInterruptionPolicy.qualifyingSeconds(i.startedAt(),resumedAt);
        try(PreparedStatement ps=c.prepareStatement("""
                UPDATE ticket_interruptions SET actual_resumption_at=?,qualifying_duration_seconds=?,
                    interruption_status='COMPLETED',post_resolution_delay_reason=?
                WHERE interruption_id=? AND interruption_status='ACTIVE'
                """)){ps.setTimestamp(1,Timestamp.from(resumedAt));ps.setLong(2,seconds);
            if(delayReason==null||delayReason.isBlank())ps.setNull(3,java.sql.Types.VARCHAR);else ps.setString(3,delayReason);
            ps.setLong(4,i.interruptionId());
            if(ps.executeUpdate()!=1)throw new SQLException("Active interruption changed concurrently.");}
        if (seconds == 0) return;
        try(PreparedStatement ps=c.prepareStatement("""
                INSERT INTO ticket_sla_adjustments
                    (ticket_id,interruption_id,adjustment_type,idempotency_key,adjustment_seconds,
                     adjustment_reason,applied_by_user_id,applied_at)
                SELECT ?,?,'INTERRUPTION',?,?,?,?,?
                WHERE EXISTS (SELECT 1 FROM ticket_sla_deadlines WHERE ticket_id=?)
                """)){
            ps.setLong(1, i.pausedTicketId());ps.setLong(2,i.interruptionId());ps.setString(3,UUID.randomUUID().toString());
            ps.setLong(4,seconds);ps.setString(5,"HoD-authorised interruption: "+i.reason());
            ps.setLong(6,actorId);ps.setTimestamp(7,Timestamp.from(resumedAt));ps.setLong(8,i.pausedTicketId());
            int inserted=ps.executeUpdate();
            if(inserted==1){try(PreparedStatement update=c.prepareStatement("""
                    UPDATE ticket_sla_deadlines SET effective_deadline_at=DATE_ADD(effective_deadline_at,INTERVAL ? SECOND),
                        cumulative_adjustment_seconds=cumulative_adjustment_seconds+?,recalculated_at=?
                    WHERE ticket_id=?
                    """)){update.setLong(1,seconds);update.setLong(2,seconds);update.setTimestamp(3,Timestamp.from(resumedAt));update.setLong(4,i.pausedTicketId());
                if(update.executeUpdate()!=1)throw new SQLException("SLA deadline adjustment was not applied.");}
                try(PreparedStatement marker=c.prepareStatement("UPDATE ticket_interruptions SET sla_adjustment_applied_at=? WHERE interruption_id=? AND interruption_status='COMPLETED' AND sla_adjustment_applied_at IS NULL")){
                    marker.setTimestamp(1,Timestamp.from(resumedAt));marker.setLong(2,i.interruptionId());
                    if(marker.executeUpdate()!=1)throw new SQLException("The interruption SLA adjustment marker was not applied.");}}
        }
    }

    public record Candidate(long ticketId,String ticketNumber,long departmentId,long requesterId,
                            String status,String priority,int priorityRank){}
    public static final class WorkloadTicket {
        private final long ticketId,technicianId,departmentId;private final String ticketNumber,priority,status,technicianName;
        public WorkloadTicket(long ticketId,String ticketNumber,String priority,String status,long technicianId,String technicianName,long departmentId){
            this.ticketId=ticketId;this.ticketNumber=ticketNumber;this.priority=priority;this.status=status;
            this.technicianId=technicianId;this.technicianName=technicianName;this.departmentId=departmentId;
        }
        public long getTicketId(){return ticketId;}public String getTicketNumber(){return ticketNumber;}
        public String getPriority(){return priority;}public String getStatus(){return status;}
        public long getTechnicianId(){return technicianId;}public String getTechnicianName(){return technicianName;}
        public long getDepartmentId(){return departmentId;}
    }
    public record PriorityInterruptionPolicy(boolean enabled,int minimumRankGap){
        public boolean isEnabled(){return enabled;}
        public int getMinimumRankGap(){return minimumRankGap;}
        public static boolean allows(boolean enabled,int gap,int pausedRank,int newPriorityRank){
            return enabled&&gap>0&&pausedRank>newPriorityRank&&pausedRank-newPriorityRank>=gap;
        }
        public static long qualifyingSeconds(Instant startedAt,Instant resumedAt){
            return Math.max(0,java.time.Duration.between(startedAt,resumedAt).getSeconds());
        }
        public static boolean requiresDelayReason(Instant resolvedAt,Instant resumedAt){
            return resolvedAt!=null&&resumedAt.isAfter(resolvedAt);
        }
    }
    public record ActiveAssignment(long assignmentId,long assigneeId,long assignerId,long departmentId,
                                   long assigneeRoleId,long assignerRoleId){}
    public record InterruptionToResume(long interruptionId,long pausedTicketId,long higherTicketId,
                                       Instant resolvedAt,Instant startedAt,long departmentId,String reason){}
}
