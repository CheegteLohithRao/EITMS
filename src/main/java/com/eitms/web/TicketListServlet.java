package com.eitms.web;

import com.eitms.dao.TicketDao;
import com.eitms.model.TicketFilter;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.security.TicketVisibility;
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

@WebServlet("/tickets")
public final class TicketListServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(TicketListServlet.class.getName());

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
            int page = parsePage(request.getParameter("page"));
            TicketFilter filter = TicketFilter.from(
                    request.getParameter("q"),
                    request.getParameter("status"),
                    request.getParameter("priority"));
            TicketDao dao = new TicketDao(WebSupport.database(getServletContext()));
            request.setAttribute("ticketPage", dao.findPage(
                    TicketVisibility.from(user.getUserId(), access), filter, page));
            request.setAttribute("filter", filter);
            request.setAttribute("canSubmit", access.canSubmitFor(user.getHomeDepartmentId()));
            request.setAttribute("pendingVerifications",
                    dao.findPendingVerifications(user.getUserId()));

            HttpSession session = request.getSession(false);
            if (session != null) {
                Object created = session.getAttribute("eitms.ticketCreated");
                if (created instanceof String reference) {
                    request.setAttribute("createdReference", reference);
                    session.removeAttribute("eitms.ticketCreated");
                }
            }
            request.getRequestDispatcher("/WEB-INF/views/tickets.jsp").forward(request, response);
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load authorized ticket list.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Tickets are temporarily unavailable because the database could not be reached.");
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
