package com.eitms.web;

import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.model.TechnicianQueueFilter;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/technician/tickets")
public final class TechnicianTicketQueueServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(TechnicianTicketQueueServlet.class.getName());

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
            int page = parsePage(request.getParameter("page"));
            TechnicianQueueFilter filter = TechnicianQueueFilter.from(
                    request.getParameter("reference"),
                    request.getParameter("status"),
                    request.getParameter("priority"),
                    request.getParameter("assignedDate"),
                    request.getParameter("assignmentState"),
                    request.getParameter("overdue"));
            TechnicianWorkflowDao dao = new TechnicianWorkflowDao(WebSupport.database(getServletContext()));
            request.setAttribute("ticketPage",
                    dao.findQueue(user.getUserId(), departments, filter, page));
            request.setAttribute("filter", filter);
            request.getRequestDispatcher("/WEB-INF/views/technician-tickets.jsp").forward(request, response);
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load technician ticket queue.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The technician queue is temporarily unavailable because the database could not be reached.");
        }
    }

    private static int parsePage(String value) {
        if (value == null || value.isBlank()) {
            return 1;
        }
        try {
            int page = Integer.parseInt(value);
            if (page < 1 || page > 100000) {
                throw new IllegalArgumentException("Page is out of range.");
            }
            return page;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Page is invalid.", exception);
        }
    }
}
