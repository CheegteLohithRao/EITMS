package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.service.HodApprovalService;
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

@WebServlet("/tickets/decision")
public final class TicketApprovalServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(TicketApprovalServlet.class.getName());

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
        long stageId;
        int cycleNumber;
        try {
            ticketId = Long.parseLong(request.getParameter("ticketId"));
            stageId = Long.parseLong(request.getParameter("stageId"));
            cycleNumber = Integer.parseInt(request.getParameter("cycleNumber"));
            if (ticketId <= 0 || stageId <= 0 || cycleNumber <= 0) {
                throw new NumberFormatException("Identifiers must be positive.");
            }
        } catch (NumberFormatException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String decision = request.getParameter("decision");
        String remarks = request.getParameter("remarks");

        try {
            var connections = WebSupport.database(getServletContext());
            HodApprovalService service = new HodApprovalService(connections, new HodWorkflowDao(connections));
            String newStatus = service.decide(user, access, ticketId, stageId, cycleNumber, decision, remarks);

            HttpSession session = request.getSession(false);
            if (session != null) {
                String message = "REJECTED".equals(decision)
                        ? "Ticket approval was rejected and the requester has been notified."
                        : ("APPROVED".equals(newStatus)
                            ? "Ticket approved and ready for department assignment."
                            : "Your approval stage was recorded; awaiting remaining department approvals.");
                session.setAttribute("eitms.workflowSuccess", message);
            }
            response.sendRedirect(request.getContextPath() + "/approvals?status="
                    + ("REJECTED".equals(decision) ? "REJECTED" : "APPROVED"));
        } catch (SecurityException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (WorkflowActionException exception) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.setAttribute("eitms.workflowError", exception.getMessage());
            }
            response.sendRedirect(request.getContextPath() + "/tickets/view?id=" + ticketId);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "HoD approval decision failed.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The approval decision could not be saved because the database is temporarily unavailable.");
        }
    }
}
