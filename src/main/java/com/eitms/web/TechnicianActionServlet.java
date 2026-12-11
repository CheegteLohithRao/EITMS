package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.dao.PriorityInterruptionDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.service.TechnicianWorkflowService;
import com.eitms.service.PriorityInterruptionService;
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

@WebServlet("/technician/action")
public final class TechnicianActionServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(TechnicianActionServlet.class.getName());

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        if (access.departmentsForRole("TECHNICIAN").isEmpty()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        long ticketId;
        long assignmentId = 0;
        String action = request.getParameter("action");
        try {
            ticketId = parsePositive(request.getParameter("ticketId"));
            if (!"RESUME_INTERRUPTED".equals(action)) {
                assignmentId = parsePositive(request.getParameter("assignmentId"));
            }
        } catch (NumberFormatException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        try {
            var connections = WebSupport.database(getServletContext());
            TechnicianWorkflowService service = new TechnicianWorkflowService(
                    connections, new HodWorkflowDao(connections), new TechnicianWorkflowDao(connections));
            switch (action == null ? "" : action) {
                case "RESUME_INTERRUPTED" -> new PriorityInterruptionService(connections,
                        new HodWorkflowDao(connections), new TechnicianWorkflowDao(connections),
                        new PriorityInterruptionDao(connections)).resume(user, access, ticketId,
                        request.getParameter("remark"));
                case "ACCEPT" -> service.accept(user, access, ticketId, assignmentId);
                case "START" -> service.startWork(user, access, ticketId, assignmentId);
                case "WORK_LOG" -> service.addWorkLog(user, access, ticketId, assignmentId,
                        request.getParameter("workPerformed"),
                        request.getParameter("findings"),
                        request.getParameter("actionsTaken"),
                        request.getParameter("progressUpdate"),
                        parseOptionalMinutes(request.getParameter("durationMinutes")));
                case "HOLD" -> service.placeOnHold(user, access, ticketId, assignmentId,
                        request.getParameter("reason"));
                case "RESUME" -> service.resumeWork(user, access, ticketId, assignmentId,
                        request.getParameter("remark"));
                case "RESOLVE" -> service.resolve(user, access, ticketId, assignmentId,
                        request.getParameter("resolutionSummary"),
                        request.getParameter("resolutionNotes"));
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
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Technician workflow action failed.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The technician action could not be saved because the database is temporarily unavailable.");
        }
    }

    private static long parsePositive(String value) {
        long parsed = Long.parseLong(value);
        if (parsed <= 0) {
            throw new NumberFormatException("Identifier must be positive.");
        }
        return parsed;
    }

    private static Integer parseOptionalMinutes(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Time spent must be a whole number of minutes.", exception);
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
            case "ACCEPT" -> "Assignment accepted.";
            case "START" -> "Work started.";
            case "WORK_LOG" -> "Work update recorded.";
            case "HOLD" -> "Ticket placed on hold and the requester and HoD notified.";
            case "RESUME" -> "Work resumed and the requester and HoD notified.";
            case "RESOLVE" -> "Resolution submitted for verification; the requester and HoD notified.";
            case "RESUME_INTERRUPTED" -> "Interrupted work resumed and the SLA adjustment recorded.";
            default -> "Technician action completed.";
        };
    }
}
