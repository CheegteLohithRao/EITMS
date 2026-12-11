package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.SlaManagementDao;
import com.eitms.dao.PriorityInterruptionDao;
import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.security.CsrfTokens;
import com.eitms.service.SlaManagementService;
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

@WebServlet("/admin/sla")
public final class SlaPolicyServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(SlaPolicyServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        try {
            var connections = WebSupport.database(getServletContext());
            SlaManagementService service = new SlaManagementService(
                    connections, new SlaManagementDao(connections),
                    new HodWorkflowDao(connections));
            request.setAttribute("slaPolicies", service.listPolicies(user, access));
            request.setAttribute("slaPerformance",
                    service.departmentPerformance(user, access));
            request.setAttribute("slaPriorityPerformance",
                    service.priorityPerformance(user, access));
            request.setAttribute("slaMonthlyTrends",
                    service.monthlyTrends(user, access));
            request.setAttribute("priorityInterruptionPolicy",new PriorityInterruptionService(
                    connections,new HodWorkflowDao(connections),new TechnicianWorkflowDao(connections),
                    new PriorityInterruptionDao(connections)).policy(user,access));
            request.setAttribute("slaEscalationPolicy",service.escalationPolicy(user,access));
            request.setAttribute(WebAttributes.CSRF_TOKEN,
                    CsrfTokens.ensure(request.getSession(true)));
            request.getRequestDispatcher("/WEB-INF/views/admin-sla.jsp").forward(request, response);
        } catch (SecurityException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load SLA management data.", exception);
            WebSupport.forwardError(request, response,
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "SLA management is temporarily unavailable.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        try {
            var connections = WebSupport.database(getServletContext());
            if("UPDATE_ESCALATION_POLICY".equals(request.getParameter("action"))){
                int warning=Integer.parseInt(request.getParameter("warningPercent"));
                int critical=Integer.parseInt(request.getParameter("criticalPercent"));
                new SlaManagementService(connections,new SlaManagementDao(connections),new HodWorkflowDao(connections))
                        .updateEscalationPolicy(user,access,warning,critical,"true".equals(request.getParameter("notifyAdmins")));
                response.sendRedirect(request.getContextPath()+"/admin/sla");return;
            }
            if("UPDATE_INTERRUPTION_POLICY".equals(request.getParameter("action"))){
                int gap=Integer.parseInt(request.getParameter("minimumRankGap"));
                new PriorityInterruptionService(connections,new HodWorkflowDao(connections),
                        new TechnicianWorkflowDao(connections),new PriorityInterruptionDao(connections))
                        .updatePolicy(user,access,Boolean.parseBoolean(request.getParameter("enabled")),gap);
                response.sendRedirect(request.getContextPath()+"/admin/sla");return;
            }
            long requestTypeId = Long.parseLong(request.getParameter("requestTypeId"));
            int targetSeconds = Integer.parseInt(request.getParameter("targetSeconds"));
            String priorityCode = request.getParameter("priorityCode");
            String policyCode = request.getParameter("policyCode");
            String description = request.getParameter("description");
            SlaManagementService service = new SlaManagementService(
                    connections, new SlaManagementDao(connections),
                    new HodWorkflowDao(connections));
            service.createPolicyVersion(user, access, policyCode, description,
                    requestTypeId, priorityCode, targetSeconds);
            response.sendRedirect(request.getContextPath() + "/admin/sla");
        } catch (NumberFormatException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SecurityException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (WorkflowActionException exception) {
            response.sendRedirect(request.getContextPath() + "/admin/sla");
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to create SLA policy version.", exception);
            WebSupport.forwardError(request, response,
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The SLA policy could not be saved.");
        }
    }
}
