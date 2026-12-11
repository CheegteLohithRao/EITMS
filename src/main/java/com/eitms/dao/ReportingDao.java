package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.ReportFilter;
import com.eitms.model.ReportTicket;
import java.sql.*;
import java.util.*;

/** SQL aggregates and paginated ticket rows; scope predicates are always included in the DAO query. */
public final class ReportingDao {
    private final DatabaseConnectionProvider connections;
    public ReportingDao(DatabaseConnectionProvider connections){this.connections=connections;}
    public record Scope(boolean admin,Set<Long> departments,String role,long userId){}
    public record ReportData(long total,long open,long pending,long resolved,long closed,long breaches,
            long overdue,long approvalsPending,long approvalsApproved,long approvalsRejected,
            long interrupted,long resumed,
            double compliance,double averageResolutionSeconds,List<Map<String,Object>> byDepartment,
            List<Map<String,Object>> byPriority,List<Map<String,Object>> byRequestType,
            List<Map<String,Object>> monthly,List<Map<String,Object>> workload,List<Map<String,Object>> crossDepartment){}

    public ReportData dashboard(Scope scope,ReportFilter f)throws SQLException{
        try(Connection c=connections.getConnection()){
            String where=where(scope,f);List<Object> args=args(scope,f);
            long total=scalar(c,"SELECT COUNT(*) FROM tickets t "+where,args);
            long open=scalar(c,"SELECT COUNT(*) FROM tickets t "+where+" AND t.current_status IN ('ASSIGNED','IN_PROGRESS','ON_HOLD','REOPENED')",args);
            long pending=scalar(c,"SELECT COUNT(*) FROM tickets t "+where+" AND t.current_status IN ('SUBMITTED','PENDING_HOD_APPROVAL','APPROVED','PENDING_VERIFICATION')",args);
            long resolved=scalar(c,"SELECT COUNT(*) FROM tickets t "+where+" AND t.current_status IN ('RESOLVED','PENDING_VERIFICATION','CLOSED')",args);
            long closed=scalar(c,"SELECT COUNT(*) FROM tickets t "+where+" AND t.current_status='CLOSED'",args);
            long slaCount=scalar(c,"SELECT COUNT(*) FROM tickets t JOIN ticket_sla_deadlines dl ON dl.ticket_id=t.ticket_id "+where,args);
            long breaches=scalar(c,"SELECT COUNT(*) FROM tickets t JOIN ticket_sla_deadlines dl ON dl.ticket_id=t.ticket_id "+where+" AND dl.effective_deadline_at<UTC_TIMESTAMP(6)",args);
            long overdue=scalar(c,"SELECT COUNT(*) FROM tickets t JOIN ticket_sla_deadlines dl ON dl.ticket_id=t.ticket_id "+where+" AND dl.effective_deadline_at<UTC_TIMESTAMP(6) AND t.current_status NOT IN ('CLOSED','REJECTED')",args);
            long approvalPending=scalar(c,"SELECT COUNT(*) FROM ticket_approval_stages s JOIN tickets t ON t.ticket_id=s.ticket_id "+where+" AND s.stage_status='PENDING'",args);
            long approvalApproved=scalar(c,"SELECT COUNT(*) FROM ticket_approval_decisions a JOIN tickets t ON t.ticket_id=a.ticket_id "+where+" AND a.decision='APPROVED'",args);
            long approvalRejected=scalar(c,"SELECT COUNT(*) FROM ticket_approval_decisions a JOIN tickets t ON t.ticket_id=a.ticket_id "+where+" AND a.decision='REJECTED'",args);
            long interrupted=interruptionCount(c,scope,f,false),resumed=interruptionCount(c,scope,f,true);
            double average=averageResolution(c,scope,f);
            return new ReportData(total,open,pending,resolved,closed,breaches,overdue,approvalPending,
                    approvalApproved,approvalRejected,interrupted,resumed,
                    slaCount==0?0:100.0*(slaCount-breaches)/slaCount,average,
                    aggregate(c,"SELECT d.department_name label,COUNT(*) amount FROM tickets t JOIN departments d ON d.department_id=t.receiving_department_id "+where+" GROUP BY d.department_id,d.department_name ORDER BY amount DESC",args),
                    aggregate(c,"SELECT t.priority_code label,COUNT(*) amount FROM tickets t "+where+" GROUP BY t.priority_code ORDER BY t.priority_code",args),
                    aggregate(c,"SELECT rt.type_name label,COUNT(*) amount FROM tickets t JOIN ticket_request_types rt ON rt.request_type_id=t.request_type_id "+where+" GROUP BY rt.request_type_id,rt.type_name ORDER BY amount DESC",args),
                    monthly(c,scope,f),
                    workload(c,scope,f),
                    aggregate(c,"SELECT IF(t.requesting_department_id<>t.receiving_department_id,'Cross-department','Same department') label,COUNT(*) amount FROM tickets t "+where+" GROUP BY IF(t.requesting_department_id<>t.receiving_department_id,'Cross-department','Same department')",args));
        }
    }
    private long interruptionCount(Connection c,Scope scope,ReportFilter f,boolean completed)throws SQLException{
        String w=where(scope,f);String sql="SELECT COUNT(DISTINCT i.interruption_id) FROM ticket_interruptions i JOIN tickets t ON t.ticket_id=i.paused_ticket_id "+w+
                (completed?" AND i.interruption_status='COMPLETED'":" AND i.interruption_status<>'CANCELLED'");
        return scalar(c,sql,args(scope,f));
    }
    private List<Map<String,Object>> monthly(Connection c,Scope scope,ReportFilter f)throws SQLException{
        String where=where(scope,f);
        String sql="SELECT month_value label,SUM(submitted) amount,SUM(closed) closed FROM ("+
                "SELECT DATE_FORMAT(COALESCE(t.first_submitted_at,t.created_at),'%Y-%m') month_value,1 submitted,0 closed FROM tickets t "+where+
                " UNION ALL SELECT DATE_FORMAT(h.happened_at,'%Y-%m') month_value,0 submitted,1 closed FROM tickets t JOIN ticket_status_history h ON h.ticket_id=t.ticket_id AND h.new_status='CLOSED' "+where+
                ") trend GROUP BY month_value ORDER BY month_value DESC LIMIT 36";
        List<Object> a=args(scope,f);List<Object> both=new ArrayList<>(a);both.addAll(a);return aggregate(c,sql,both);
    }
    public List<ReportTicket> page(Scope scope,ReportFilter f,int page,int size)throws SQLException{
        String where=where(scope,f);String sql="""
          SELECT t.ticket_id,t.ticket_number,rev.subject,requester.full_name requester,
                 rd.department_name requesting_department,xd.department_name receiving_department,
                 rt.type_name,t.priority_code,t.current_status,t.first_submitted_at,
                 (SELECT MAX(h.happened_at) FROM ticket_status_history h WHERE h.ticket_id=t.ticket_id AND h.new_status='CLOSED') closed_at,
                 TIMESTAMPDIFF(SECOND,UTC_TIMESTAMP(6),dl.effective_deadline_at) remaining,
                 (dl.effective_deadline_at<UTC_TIMESTAMP(6) AND t.current_status NOT IN ('CLOSED','REJECTED')) breached
          FROM tickets t JOIN ticket_revisions rev ON rev.ticket_id=t.ticket_id AND rev.revision_number=(SELECT MAX(r.revision_number) FROM ticket_revisions r WHERE r.ticket_id=t.ticket_id)
          JOIN users requester ON requester.user_id=t.requester_user_id
          JOIN departments rd ON rd.department_id=t.requesting_department_id
          JOIN departments xd ON xd.department_id=t.receiving_department_id
          JOIN ticket_request_types rt ON rt.request_type_id=t.request_type_id
          LEFT JOIN ticket_sla_deadlines dl ON dl.ticket_id=t.ticket_id
          """+where+" ORDER BY COALESCE(t.first_submitted_at,t.created_at) DESC,t.ticket_id DESC LIMIT ? OFFSET ?";
        List<ReportTicket> out=new ArrayList<>();
        try(Connection c=connections.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            int i=bind(p,args(scope,f),1);p.setInt(i++,size);p.setInt(i,page*size);
            try(ResultSet r=p.executeQuery()){while(r.next()){
                Timestamp sub=r.getTimestamp("first_submitted_at"),closed=r.getTimestamp("closed_at");long rem=r.getLong("remaining");Long remaining=r.wasNull()?null:rem;
                out.add(new ReportTicket(r.getLong("ticket_id"),r.getString("ticket_number"),r.getString("subject"),r.getString("requester"),r.getString("requesting_department"),r.getString("receiving_department"),r.getString("type_name"),r.getString("priority_code"),r.getString("current_status"),sub==null?null:sub.toInstant(),closed==null?null:closed.toInstant(),remaining,r.getBoolean("breached")));
            }}
        }return List.copyOf(out);
    }
    public List<ReportTicket> exportRows(Scope scope,ReportFilter f,int max)throws SQLException{
        List<ReportTicket> all=new ArrayList<>();for(int page=0;all.size()<max;page++){
            List<ReportTicket> part=page(scope,f,page,Math.min(1000,max-all.size()));if(part.isEmpty())break;all.addAll(part);
        }return List.copyOf(all);
    }
    private List<Map<String,Object>> workload(Connection c,Scope s,ReportFilter f)throws SQLException{
        if(!s.admin()&&!("HOD".equals(s.role())))return List.of();
        String sql="SELECT u.full_name label,COUNT(DISTINCT CASE WHEN t.current_status NOT IN ('CLOSED','REJECTED') THEN t.ticket_id END) amount, "+
                "COUNT(DISTINCT CASE WHEN t.current_status='CLOSED' THEN t.ticket_id END) completed FROM users u JOIN ticket_assignments a ON a.assignee_user_id=u.user_id "+
                "JOIN tickets t ON t.ticket_id=a.ticket_id "+where(s,f)+" GROUP BY u.user_id,u.full_name ORDER BY amount DESC LIMIT 100";
        return aggregate(c,sql,args(s,f));
    }
    private static double averageResolution(Connection c,Scope s,ReportFilter f)throws SQLException{
        String sql="SELECT COALESCE(AVG(TIMESTAMPDIFF(SECOND,t.first_submitted_at,h.happened_at)),0) FROM tickets t JOIN ticket_status_history h ON h.ticket_id=t.ticket_id AND h.new_status='CLOSED' "+where(s,f);
        try(PreparedStatement p=c.prepareStatement(sql)){bind(p,args(s,f),1);try(ResultSet r=p.executeQuery()){r.next();return r.getDouble(1);}}
    }
    private static long scalar(Connection c,String sql,List<Object>a)throws SQLException{try(PreparedStatement p=c.prepareStatement(sql)){bind(p,a,1);try(ResultSet r=p.executeQuery()){r.next();return r.getLong(1);}}}
    private static List<Map<String,Object>> aggregate(Connection c,String sql,List<Object>a)throws SQLException{
        List<Map<String,Object>> out=new ArrayList<>();try(PreparedStatement p=c.prepareStatement(sql)){bind(p,a,1);try(ResultSet r=p.executeQuery()){ResultSetMetaData m=r.getMetaData();while(r.next()){Map<String,Object> row=new LinkedHashMap<>();for(int i=1;i<=m.getColumnCount();i++)row.put(m.getColumnLabel(i),r.getObject(i));out.add(row);}}}return List.copyOf(out);
    }
    private static String where(Scope s,ReportFilter f){StringBuilder w=new StringBuilder("WHERE 1=1");
        if(!s.admin()){
            if("HOD".equals(s.role())){String marks=String.join(",",Collections.nCopies(s.departments().size(),"?"));w.append(" AND (t.requesting_department_id IN (").append(marks).append(") OR t.receiving_department_id IN (").append(marks).append("))");}
            else if("TECHNICIAN".equals(s.role()))w.append(" AND EXISTS(SELECT 1 FROM ticket_assignments ax WHERE ax.ticket_id=t.ticket_id AND ax.assignee_user_id=?)");
            else w.append(" AND t.requester_user_id=?");
        }
        if(f.startDate()!=null)w.append(" AND COALESCE(t.first_submitted_at,t.created_at)>=?");if(f.endDate()!=null)w.append(" AND COALESCE(t.first_submitted_at,t.created_at)<DATE_ADD(?,INTERVAL 1 DAY)");
        if(f.departmentId()!=null)w.append(" AND (t.requesting_department_id=? OR t.receiving_department_id=?)");if(f.priority()!=null)w.append(" AND t.priority_code=?");if(f.requestTypeId()!=null)w.append(" AND t.request_type_id=?");if(f.status()!=null)w.append(" AND t.current_status=?");if(!f.search().isBlank())w.append(" AND (t.ticket_number LIKE ? OR EXISTS(SELECT 1 FROM ticket_revisions sr WHERE sr.ticket_id=t.ticket_id AND sr.subject LIKE ?))");return w.toString();
    }
    private static List<Object> args(Scope s,ReportFilter f){List<Object>a=new ArrayList<>();if(!s.admin()){if("HOD".equals(s.role())){s.departments().stream().sorted().forEach(a::add);s.departments().stream().sorted().forEach(a::add);}else a.add(s.userId());}
        if(f.startDate()!=null)a.add(java.sql.Date.valueOf(f.startDate()));if(f.endDate()!=null)a.add(java.sql.Date.valueOf(f.endDate()));if(f.departmentId()!=null){a.add(f.departmentId());a.add(f.departmentId());}if(f.priority()!=null)a.add(f.priority());if(f.requestTypeId()!=null)a.add(f.requestTypeId());if(f.status()!=null)a.add(f.status());if(!f.search().isBlank()){a.add("%"+f.search()+"%");a.add("%"+f.search()+"%");}return a;}
    private static int bind(PreparedStatement p,List<Object>a,int i)throws SQLException{for(Object v:a){if(v instanceof Long n)p.setLong(i++,n);else if(v instanceof Integer n)p.setInt(i++,n);else if(v instanceof java.sql.Date d)p.setDate(i++,d);else p.setObject(i++,v);}return i;}
}
