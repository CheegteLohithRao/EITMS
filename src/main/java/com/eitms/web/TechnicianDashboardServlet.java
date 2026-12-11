package com.eitms.web;

import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.PriorityInterruptionDao;
import com.eitms.model.TechnicianDashboardStats;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.service.PriorityInterruptionService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/technician")
public final class TechnicianDashboardServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(TechnicianDashboardServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        var departments = access.departmentsForRole("TECHNICIAN");
        if (departments.isEmpty()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            TechnicianWorkflowDao dao = new TechnicianWorkflowDao(WebSupport.database(getServletContext()));
            TechnicianDashboardStats stats = dao.dashboardStats(user.getUserId(), departments);
            request.setAttribute("technicianStats", stats);
            request.setAttribute("recentWorkActivity", dao.recentWorkActivity(user.getUserId(), departments));
            request.setAttribute("interruptionHistory", new PriorityInterruptionService(
                    WebSupport.database(getServletContext()),new HodWorkflowDao(WebSupport.database(getServletContext())),
                    dao,new PriorityInterruptionDao(WebSupport.database(getServletContext())))
                    .technicianHistory(user,access));
            request.setAttribute("csrfToken",com.eitms.security.CsrfTokens.ensure(request.getSession(true)));
            request.getRequestDispatcher("/WEB-INF/views/technician-dashboard.jsp").forward(request, response);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load technician dashboard.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The technician dashboard is temporarily unavailable because the database could not be reached.");
        }
    }
}
