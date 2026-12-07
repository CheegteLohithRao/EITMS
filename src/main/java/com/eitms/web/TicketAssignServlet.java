package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.service.TicketAssignmentService;
import com.eitms.service.WorkflowActionException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/tickets/assign")
public final class TicketAssignServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(TicketAssignServlet.class.getName());

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        if (access.departmentsForRole("HOD").isEmpty()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        long ticketId;
        long assigneeUserId = 0;
        try {
            ticketId = Long.parseLong(request.getParameter("ticketId"));
            if (ticketId <= 0) {
                throw new NumberFormatException("Ticket ID must be positive.");
            }
            String assigneeParam = request.getParameter("assigneeUserId");
            if (assigneeParam != null && !assigneeParam.isBlank()) {
                assigneeUserId = Long.parseLong(assigneeParam.trim());
            }
        } catch (NumberFormatException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String reason = request.getParameter("reason");
        try {
            var connections = WebSupport.database(getServletContext());
            TicketAssignmentService service = new TicketAssignmentService(
                    connections, new HodWorkflowDao(connections));
            service.assign(user, access, ticketId, assigneeUserId, reason);

            HttpSession session = request.getSession(false);
            if (session != null) {
                session.setAttribute("eitms.workflowSuccess",
                        "Ticket assigned successfully. Assignee and requester have been notified.");
            }
            response.sendRedirect(request.getContextPath() + "/tickets/view?id=" + ticketId);
        } catch (SecurityException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (WorkflowActionException exception) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.setAttribute("eitms.workflowError", exception.getMessage());
            }
            response.sendRedirect(request.getContextPath() + "/tickets/view?id=" + ticketId);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Ticket assignment failed.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The ticket assignment could not be saved because the database is temporarily unavailable.");
        }
    }
}
