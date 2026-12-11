package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.PriorityInterruptionDao;
import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.model.InterruptionSummary;
import com.eitms.model.TechnicianWorkload;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class PriorityInterruptionService {
    private final DatabaseConnectionProvider connections;
    private final HodWorkflowDao hodDao;
    private final TechnicianWorkflowDao techDao;
    private final PriorityInterruptionDao interruptionDao;

    public PriorityInterruptionService(DatabaseConnectionProvider connections,
                                       HodWorkflowDao hodDao, TechnicianWorkflowDao techDao,
                                       PriorityInterruptionDao interruptionDao) {
        this.connections=connections;this.hodDao=hodDao;this.techDao=techDao;
        this.interruptionDao=interruptionDao;
    }

    public List<TechnicianWorkload> workload(SessionUser actor,AccessContext access)
            throws SQLException {
        requireHod(actor,access);
        return interruptionDao.workload(access.departmentsForRole("HOD"));
    }

    public List<PriorityInterruptionDao.WorkloadTicket> interruptionDaoWorkTickets(
            SessionUser actor,AccessContext access)throws SQLException{
        requireHod(actor,access);
        return interruptionDao.activeWorkTickets(access.departmentsForRole("HOD"));
    }

    public List<PriorityInterruptionDao.WorkloadTicket> interruptionDaoPriorityTickets(
            SessionUser actor,AccessContext access)throws SQLException{
        requireHod(actor,access);
        return interruptionDao.interruptiblePriorityTickets(access.departmentsForRole("HOD"));
    }

    public List<PriorityInterruptionDao.WorkloadTicket> completionHistory(SessionUser actor,AccessContext access)
            throws SQLException{
        requireHod(actor,access);
        return interruptionDao.completedWorkTickets(access.departmentsForRole("HOD"));
    }

    public List<InterruptionSummary> history(SessionUser actor,AccessContext access)
            throws SQLException {
        requireHod(actor,access);
        return interruptionDao.interruptions(access.departmentsForRole("HOD"),null);
    }

    public List<InterruptionSummary> technicianHistory(SessionUser actor,AccessContext access)
            throws SQLException {
        if(actor==null||access==null||access.departmentsForRole("TECHNICIAN").isEmpty())
            throw new SecurityException("An active technician role is required.");
        return interruptionDao.interruptions(access.departmentsForRole("TECHNICIAN"),actor.getUserId());
    }

    public PriorityInterruptionDao.PriorityInterruptionPolicy policy(SessionUser actor,AccessContext access)
            throws SQLException {
        if(actor==null||access==null||!access.hasOrganizationRole("ADMIN"))
            throw new SecurityException("Only an organization administrator can configure interruption policy.");
        return interruptionDao.readPolicy();
    }

    public void updatePolicy(SessionUser actor,AccessContext access,boolean enabled,int minimumRankGap)
            throws SQLException,WorkflowActionException {
        if(actor==null||access==null||!access.hasOrganizationRole("ADMIN"))
            throw new SecurityException("Only an organization administrator can configure interruption policy.");
        if(minimumRankGap<1||minimumRankGap>3)
            throw new WorkflowActionException("Minimum priority rank gap must be from 1 to 3.");
        try(Connection c=connections.getConnection()){
            c.setAutoCommit(false);
            try{var before=interruptionDao.readPolicy(c);
                interruptionDao.savePolicy(c,enabled,minimumRankGap,actor.getUserId());
                interruptionDao.auditPolicyChange(c,actor.getUserId(),before,enabled,minimumRankGap,Instant.now());
                c.commit();}
            catch(SQLException|RuntimeException ex){rollback(c,ex);throw ex;}
        }
    }

    public void authorize(SessionUser actor,AccessContext access,long pausedTicketId,
                          long higherTicketId,long technicianId,String reason)
            throws SQLException,WorkflowActionException {
        requireHod(actor,access);
        String normalized=reason==null?"":reason.trim();
        if(normalized.isEmpty())throw new WorkflowActionException("An interruption reason is required.");
        if(normalized.length()>2000)throw new WorkflowActionException("Interruption reason must be 2,000 characters or fewer.");
        if(pausedTicketId<=0||higherTicketId<=0||technicianId<=0||pausedTicketId==higherTicketId)
            throw new WorkflowActionException("Choose two different tickets and an eligible technician.");
        Instant now=Instant.now();
        try(Connection c=connections.getConnection()){
            c.setAutoCommit(false);
            try{
                long first=Math.min(pausedTicketId,higherTicketId),second=Math.max(pausedTicketId,higherTicketId);
                var lockedFirst=interruptionDao.lockCandidate(c,first);
                var lockedSecond=interruptionDao.lockCandidate(c,second);
                if(lockedFirst==null||lockedSecond==null)throw new WorkflowActionException("A selected ticket could not be found.");
                var paused=pausedTicketId==first?lockedFirst:lockedSecond;
                var urgent=higherTicketId==first?lockedFirst:lockedSecond;
                if(paused.departmentId()!=urgent.departmentId()
                        || !access.departmentsForRole("HOD").contains(paused.departmentId()))
                    throw new SecurityException("Both tickets must belong to a department where you are the active HoD.");
                if(hodDao.findActiveDepartmentRoleAssignmentId(c,actor.getUserId(),paused.departmentId(),"HOD")==null)
                    throw new SecurityException("Your department HoD authorization is no longer active.");
                if(!"IN_PROGRESS".equals(paused.status()))
                    throw new WorkflowActionException("Only a ticket currently in progress can be interrupted.");
                if(!"APPROVED".equals(urgent.status())&& !"ASSIGNED".equals(urgent.status()))
                    throw new WorkflowActionException("The priority ticket must be approved and ready for work.");
                if(!interruptionDao.interruptionPolicyAllows(c,paused.priorityRank(),urgent.priorityRank()))
                    throw new WorkflowActionException("This pair does not meet the configured priority escalation policy.");
                Long techRole=hodDao.findActiveDepartmentRoleAssignmentId(c,technicianId,paused.departmentId(),"TECHNICIAN");
                if(techRole==null)throw new WorkflowActionException("The selected technician is not eligible in this department.");
                var pausedAssignment=interruptionDao.lockActiveAssignment(c,pausedTicketId);
                if(pausedAssignment==null||pausedAssignment.assigneeId()!=technicianId)
                    throw new WorkflowActionException("The technician must own the active assignment being interrupted.");
                if(interruptionDao.lockInterruptionForResume(c,pausedTicketId,technicianId)!=null)
                    throw new WorkflowActionException("This ticket is already interrupted.");
                var urgentAssignment=interruptionDao.lockActiveAssignment(c,higherTicketId);
                if(urgentAssignment!=null&&urgentAssignment.assigneeId()!=technicianId)
                    throw new WorkflowActionException("The priority ticket is already assigned to another worker.");
                if(urgentAssignment==null){
                    if(!hodDao.isPhysicalGateSatisfied(c,higherTicketId))
                        throw new WorkflowActionException("Required physical documentation must be complete before reassignment.");
                    Long hodRole=hodDao.findActiveDepartmentRoleAssignmentId(c,actor.getUserId(),paused.departmentId(),"HOD");
                    insertAssignment(c,higherTicketId,paused.departmentId(),technicianId,techRole,actor.getUserId(),hodRole,now,
                            normalized.length()>1000?normalized.substring(0,1000):normalized);
                    techDao.updateTicketStatus(c,higherTicketId,"ASSIGNED",now);
                    urgent=new PriorityInterruptionDao.Candidate(urgent.ticketId(),urgent.ticketNumber(),urgent.departmentId(),urgent.requesterId(),"ASSIGNED",urgent.priority(),urgent.priorityRank());
                    urgentAssignment=interruptionDao.lockActiveAssignment(c,higherTicketId);
                }
                long interruptionId=interruptionDao.insertInterruption(c,pausedTicketId,higherTicketId,
                        paused.departmentId(),technicianId,actor.getUserId(),normalized,now);
                techDao.insertHoldInterval(c,pausedTicketId,"Priority interruption: "+normalized,now);
                techDao.updateTicketStatus(c,pausedTicketId,"ON_HOLD",now);
                techDao.insertHistory(c,pausedTicketId,actor.getUserId(),"PRIORITY_WORK_INTERRUPTED",
                        "IN_PROGRESS","ON_HOLD",normalized,pausedAssignment.assignmentId(),interruptionId,now);
                techDao.insertAudit(c,actor.getUserId(),pausedTicketId,"PRIORITY_WORK_INTERRUPTED",
                        "IN_PROGRESS","ON_HOLD",normalized,pausedAssignment.assignmentId(),now);
                techDao.insertHistory(c,higherTicketId,actor.getUserId(),"PRIORITY_WORK_ASSIGNED",
                        urgent.status(),urgent.status(),normalized,urgentAssignment.assignmentId(),interruptionId,now);
                techDao.insertAudit(c,actor.getUserId(),higherTicketId,"PRIORITY_WORK_ASSIGNED",
                        urgent.status(),urgent.status(),normalized,urgentAssignment.assignmentId(),now);
                notify(c,technicianId,pausedTicketId,"PRIORITY_INTERRUPTION","Priority work authorized",
                        "You are authorized to handle "+urgent.ticketNumber()+" ("+urgent.priority()+"). See the interruption record for the reason.",now);
                notify(c,paused.requesterId(),pausedTicketId,"TICKET_PRIORITY_INTERRUPTED","Work reprioritized",
                        "Work on "+paused.ticketNumber()+" is paused while your department handles a higher priority ticket.",now);
                notify(c,urgent.requesterId(),higherTicketId,"PRIORITY_WORK_ASSIGNED","Priority work assigned",
                        "A technician has been assigned to your "+urgent.priority()+" priority ticket.",now);
                c.commit();
            }catch(SQLException|RuntimeException|WorkflowActionException ex){rollback(c,ex);throw ex;}
        }
    }

    public void resume(SessionUser actor,AccessContext access,long pausedTicketId,String remark)
            throws SQLException,WorkflowActionException {
        if(actor==null||access==null)throw new SecurityException("Authentication is required.");
        String note=remark==null?"":remark.trim();
        if(note.isEmpty())throw new WorkflowActionException("A resumption note is required.");
        if(note.length()>2000)throw new WorkflowActionException("Resumption note must be 2,000 characters or fewer.");
        Instant now=Instant.now();
        try(Connection c=connections.getConnection()){
            c.setAutoCommit(false);
            try{
                Long higherId=interruptionDao.findActiveHigherTicket(pausedTicketId,actor.getUserId());
                if(higherId==null)throw new WorkflowActionException("No active interruption exists for this ticket.");
                long first=Math.min(pausedTicketId,higherId),second=Math.max(pausedTicketId,higherId);
                var firstTicket=interruptionDao.lockCandidate(c,first);
                var secondTicket=interruptionDao.lockCandidate(c,second);
                if(firstTicket==null||secondTicket==null)throw new WorkflowActionException("An interrupted ticket could not be found.");
                var paused=pausedTicketId==first?firstTicket:secondTicket;
                var higher=higherId==first?firstTicket:secondTicket;
                if(!access.departmentsForRole("TECHNICIAN").contains(paused.departmentId())
                        ||hodDao.findActiveDepartmentRoleAssignmentId(c,actor.getUserId(),paused.departmentId(),"TECHNICIAN")==null)
                    throw new SecurityException("Only the assigned department technician can resume this work.");
                var assignment=interruptionDao.lockActiveAssignment(c,pausedTicketId);
                if(assignment==null||assignment.assigneeId()!=actor.getUserId())
                    throw new SecurityException("Only the currently assigned technician can resume this ticket.");
                var interruption=interruptionDao.lockInterruptionForResume(c,pausedTicketId,actor.getUserId());
                if(interruption==null)throw new WorkflowActionException("No active interruption exists for this ticket.");
                if(interruption.resolvedAt()==null)throw new WorkflowActionException("Resolve the higher priority ticket before resuming this work.");
                if(now.isBefore(interruption.startedAt()))
                    throw new WorkflowActionException("The recorded interruption start is later than the current time; contact your HoD.");
                if(higher.ticketId()!=interruption.higherTicketId()
                        ||(!"PENDING_VERIFICATION".equals(higher.status())&& !"CLOSED".equals(higher.status())))
                    throw new WorkflowActionException("The higher priority ticket has not been resolved.");
                if(!"ON_HOLD".equals(paused.status()))throw new WorkflowActionException("The interrupted ticket is no longer on hold.");
                techDao.closeHoldInterval(c,pausedTicketId,note,now);
                String delayReason=PriorityInterruptionDao.PriorityInterruptionPolicy
                        .requiresDelayReason(interruption.resolvedAt(),now)?note:null;
                interruptionDao.completeInterruption(c,interruption,now,actor.getUserId(),delayReason);
                techDao.updateTicketStatus(c,pausedTicketId,"IN_PROGRESS",now);
                techDao.insertHistory(c,pausedTicketId,actor.getUserId(),"PRIORITY_WORK_RESUMED",
                        "ON_HOLD","IN_PROGRESS",note,assignment.assignmentId(),interruption.interruptionId(),now);
                techDao.insertAudit(c,actor.getUserId(),pausedTicketId,"PRIORITY_WORK_RESUMED",
                        "ON_HOLD","IN_PROGRESS",note,assignment.assignmentId(),now);
                notify(c,paused.requesterId(),pausedTicketId,"PRIORITY_WORK_RESUMED","Work resumed",
                        "Work on "+paused.ticketNumber()+" has resumed.",now);
                Long hod=techDao.findActiveDepartmentHead(c,paused.departmentId());
                if(hod!=null)notify(c,hod,pausedTicketId,"PRIORITY_WORK_RESUMED","Work resumed",
                        "The technician resumed "+paused.ticketNumber()+".",now);
                c.commit();
            }catch(SQLException|RuntimeException|WorkflowActionException ex){rollback(c,ex);throw ex;}
        }
    }

    private static void insertAssignment(Connection c,long ticket,long department,long tech,long techRole,
                                         long hod,long hodRole,Instant now,String reason)throws SQLException{
        try(PreparedStatement ps=c.prepareStatement("""
                INSERT INTO ticket_assignments
                    (ticket_id,department_id,assignee_user_id,assignee_role_assignment_id,
                     assigned_by_user_id,assigning_role_assignment_id,assigned_at,assignment_reason)
                VALUES (?,?,?,?,?,?,?,?)
                """)){ps.setLong(1,ticket);ps.setLong(2,department);ps.setLong(3,tech);ps.setLong(4,techRole);
            ps.setLong(5,hod);ps.setLong(6,hodRole);ps.setTimestamp(7,Timestamp.from(now));ps.setString(8,reason);ps.executeUpdate();}
    }

    private void notify(Connection c,long user,long ticket,String type,String title,String message,Instant at)
            throws SQLException{techDao.insertNotification(c,user,ticket,type,title,message,at);}

    private static void requireHod(SessionUser actor,AccessContext access){
        if(actor==null||access==null||access.departmentsForRole("HOD").isEmpty())
            throw new SecurityException("Only an authorized department HoD can manage priority interruptions.");
    }

    private static void rollback(Connection c,Exception e){try{c.rollback();}catch(SQLException x){e.addSuppressed(x);}}
}
