package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.PriorityInterruptionDao;
import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.security.CsrfTokens;
import com.eitms.security.SessionUser;
import com.eitms.security.AccessContext;
import com.eitms.service.PriorityInterruptionService;
import com.eitms.service.WorkflowActionException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/hod/interruption")
public final class PriorityInterruptionServlet extends HttpServlet {
    private static final Logger LOG=Logger.getLogger(PriorityInterruptionServlet.class.getName());

    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response)
            throws ServletException,IOException {
        SessionUser user=WebSupport.currentUser(request);AccessContext access=WebSupport.accessContext(request);
        if(user==null||access==null){response.sendError(401);return;}
        try{
            var connections=WebSupport.database(getServletContext());
            var service=service(connections);
            request.setAttribute("workloads",service.workload(user,access));
            request.setAttribute("activeWorkTickets",service.interruptionDaoWorkTickets(user,access));
            request.setAttribute("priorityCandidates",service.interruptionDaoPriorityTickets(user,access));
            request.setAttribute("completionHistory",service.completionHistory(user,access));
            request.setAttribute("interruptionHistory",service.history(user,access));
            request.setAttribute("csrfToken",CsrfTokens.ensure(request.getSession(true)));
            var session=request.getSession(false);
            if(session!=null){Object success=session.getAttribute("eitms.workflowSuccess");if(success instanceof String text){request.setAttribute("workflowSuccess",text);session.removeAttribute("eitms.workflowSuccess");}
                Object error=session.getAttribute("eitms.workflowError");if(error instanceof String text){request.setAttribute("workflowError",text);session.removeAttribute("eitms.workflowError");}}
            request.getRequestDispatcher("/WEB-INF/views/hod-workload.jsp").forward(request,response);
        }catch(SecurityException ex){response.sendError(403);}
        catch(SQLException ex){LOG.log(Level.SEVERE,"Unable to load HoD workload.",ex);WebSupport.forwardError(request,response,503,"Technician workload is temporarily unavailable.");}
    }

    @Override protected void doPost(HttpServletRequest request,HttpServletResponse response)
            throws IOException {
        SessionUser user=WebSupport.currentUser(request);AccessContext access=WebSupport.accessContext(request);
        if(user==null||access==null){response.sendError(401);return;}
        try{
            service(WebSupport.database(getServletContext())).authorize(user,access,
                    positive(request,"pausedTicketId"),positive(request,"higherTicketId"),
                    positive(request,"technicianId"),request.getParameter("reason"));
            request.getSession(false).setAttribute("eitms.workflowSuccess","Priority interruption authorized and recorded.");
            response.sendRedirect(request.getContextPath()+"/hod/interruption");
        }catch(IllegalArgumentException ex){response.sendError(400);}
        catch(SecurityException ex){response.sendError(403);}
        catch(WorkflowActionException ex){request.getSession(false).setAttribute("eitms.workflowError",ex.getMessage());response.sendRedirect(request.getContextPath()+"/hod/interruption");}
        catch(SQLException ex){LOG.log(Level.SEVERE,"Unable to authorize priority interruption.",ex);response.sendError(503);}
    }

    private PriorityInterruptionService service(com.eitms.config.DatabaseConnectionProvider c){
        return new PriorityInterruptionService(c,new HodWorkflowDao(c),new TechnicianWorkflowDao(c),new PriorityInterruptionDao(c));
    }
    private static long positive(HttpServletRequest request,String name){long n=Long.parseLong(request.getParameter(name));if(n<=0)throw new NumberFormatException();return n;}
}
