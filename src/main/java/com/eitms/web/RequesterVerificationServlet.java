package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.RequesterWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.service.RequesterWorkflowService;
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

@WebServlet("/tickets/verification")
public final class RequesterVerificationServlet extends HttpServlet {
    private static final Logger LOGGER =
            Logger.getLogger(RequesterVerificationServlet.class.getName());

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        long ticketId;
        try {
            ticketId = Long.parseLong(request.getParameter("ticketId"));
            if (ticketId <= 0) {
                throw new NumberFormatException("Ticket ID must be positive.");
            }
        } catch (NumberFormatException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String action = request.getParameter("action");
        try {
            var connections = WebSupport.database(getServletContext());
            RequesterWorkflowService service = new RequesterWorkflowService(
                    connections,
                    new HodWorkflowDao(connections),
                    new RequesterWorkflowDao(connections));
            switch (action == null ? "" : action) {
                case "ACCEPT" -> service.acceptResolution(user, access, ticketId);
                case "REJECT" -> service.rejectResolution(user, access, ticketId,
                        request.getParameter("reason"));
                case "REOPEN" -> service.reopen(user, access, ticketId,
                        request.getParameter("reason"));
                default -> {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                    return;
                }
            }
            flash(request, "eitms.workflowSuccess", successMessage(action));
            response.sendRedirect(request.getContextPath() + "/tickets/view?id=" + ticketId);
        } catch (SecurityException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (WorkflowActionException exception) {
            flash(request, "eitms.workflowError", exception.getMessage());
            response.sendRedirect(request.getContextPath() + "/tickets/view?id=" + ticketId);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Requester verification action failed.", exception);
            WebSupport.forwardError(request, response,
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The requester action could not be saved because the database is temporarily unavailable.");
        }
    }

    private static void flash(HttpServletRequest request, String key, String message) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.setAttribute(key, message);
        }
    }

    private static String successMessage(String action) {
        return switch (action) {
            case "ACCEPT" -> "Resolution accepted. The ticket is closed.";
            case "REJECT" -> "Resolution rejected. The ticket is returned to in-progress work.";
            case "REOPEN" -> "Ticket reopened. The existing SLA snapshot was preserved.";
            default -> "Requester action completed.";
        };
    }
}
