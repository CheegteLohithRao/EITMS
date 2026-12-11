package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.SlaManagementDao;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.service.SlaManagementService;
import com.eitms.service.WorkflowActionException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet("/tickets/sla-adjust")
public final class SlaAdjustmentServlet extends HttpServlet {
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
            long ticketId = Long.parseLong(request.getParameter("ticketId"));
            int seconds = Integer.parseInt(request.getParameter("adjustmentSeconds"));
            var connections = WebSupport.database(getServletContext());
            SlaManagementService service = new SlaManagementService(
                    connections, new SlaManagementDao(connections),
                    new HodWorkflowDao(connections));
            service.adjustDeadline(user, access, ticketId, seconds,
                    request.getParameter("reason"));
            response.sendRedirect(request.getContextPath() + "/tickets/view?id=" + ticketId);
        } catch (NumberFormatException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SecurityException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (WorkflowActionException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException exception) {
            WebSupport.forwardError(request, response,
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The SLA adjustment could not be saved.");
        }
    }
}
