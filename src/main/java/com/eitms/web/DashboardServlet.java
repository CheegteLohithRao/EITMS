package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.TicketDao;
import com.eitms.dao.SlaManagementDao;
import com.eitms.dao.PriorityInterruptionDao;
import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.model.DashboardStats;
import com.eitms.model.TicketFilter;
import com.eitms.model.TicketPage;
import com.eitms.model.TicketSummary;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.security.TicketVisibility;
import com.eitms.service.PriorityInterruptionService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/dashboard")
public final class DashboardServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(DashboardServlet.class.getName());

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
            TicketDao tickets = new TicketDao(WebSupport.database(getServletContext()));
            new SlaManagementDao(WebSupport.database(getServletContext())).evaluateNotifications();
            TicketVisibility visibility = TicketVisibility.from(user.getUserId(), access);
            DashboardStats stats = tickets.dashboardStats(visibility);
            TicketPage<TicketSummary> recent = tickets.findPage(
                    visibility, TicketFilter.from("", "", ""), 1);
            List<TicketSummary> approvals =
                    tickets.findPendingApprovals(access.departmentsForRole("HOD"));
            List<TicketSummary> assigned =
                    tickets.findAssigned(user.getUserId(), access.departmentsForRole("TECHNICIAN"));
            List<TicketSummary> pendingVerifications =
                    tickets.findPendingVerifications(user.getUserId());

            request.setAttribute("stats", stats);
            request.setAttribute("recentTickets", recent.getItems());
            request.setAttribute("pendingApprovals", approvals);
            request.setAttribute("assignedTickets", assigned);
            request.setAttribute("pendingVerifications", pendingVerifications);
            request.setAttribute("isOrganizationAdmin", access.hasOrganizationRole("ADMIN"));
            request.setAttribute("hodDepartments", access.departmentsForRole("HOD"));
            request.setAttribute("technicianDepartments", access.departmentsForRole("TECHNICIAN"));
            request.setAttribute("roleAssignments", access.getRoleAssignments());
            request.setAttribute("canSubmit",
                    access.canSubmitFor(user.getHomeDepartmentId()));
            var hodDepartments = access.departmentsForRole("HOD");
            if (!hodDepartments.isEmpty()) {
                HodWorkflowDao hodDao = new HodWorkflowDao(WebSupport.database(getServletContext()));
                request.setAttribute("hodStats", hodDao.hodDashboardStats(hodDepartments));
                request.setAttribute("recentHodTickets", hodDao.findRecentHodTickets(hodDepartments));
                var interruptionService = new PriorityInterruptionService(
                        WebSupport.database(getServletContext()),hodDao,
                        new TechnicianWorkflowDao(WebSupport.database(getServletContext())),
                        new PriorityInterruptionDao(WebSupport.database(getServletContext())));
                request.setAttribute("technicianWorkloads",interruptionService.workload(user,access));
                request.setAttribute("activeInterruptions",interruptionService.history(user,access));
            }
            request.getRequestDispatcher("/WEB-INF/views/dashboard.jsp").forward(request, response);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load role-scoped dashboard.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The dashboard is temporarily unavailable because the database could not be reached.");
        }
    }
}
