package com.eitms.web;

import com.eitms.dao.ReferenceDataDao;
import com.eitms.dao.TicketDao;
import com.eitms.model.TicketSubmission;
import com.eitms.security.AccessContext;
import com.eitms.security.CsrfTokens;
import com.eitms.security.SessionUser;
import com.eitms.service.TicketSubmissionException;
import com.eitms.service.TicketSubmissionService;
import com.eitms.service.TicketSubmissionValidator;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/tickets/new")
public final class TicketCreateServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(TicketCreateServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null || !access.canSubmitFor(user.getHomeDepartmentId())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            loadFormData(request, WebSupport.database(getServletContext()));
            request.setAttribute("selectedOwnerDepartments", Set.of());
            request.setAttribute(WebAttributes.CSRF_TOKEN,
                    CsrfTokens.ensure(request.getSession(true)));
            request.getRequestDispatcher("/WEB-INF/views/ticket-new.jsp").forward(request, response);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load ticket submission reference data.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Ticket submission is unavailable because reference data could not be loaded.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null || !access.canSubmitFor(user.getHomeDepartmentId())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Map<String, String> parseErrors = new LinkedHashMap<>();
        long requestTypeId = parsePositive(request.getParameter("requestTypeId"), "requestTypeId", parseErrors);
        long categoryId = parsePositive(request.getParameter("categoryId"), "categoryId", parseErrors);
        long receivingDepartmentId = parsePositive(
                request.getParameter("receivingDepartmentId"), "receivingDepartmentId", parseErrors);
        Set<Long> ownerIds = parseOwnerIds(request.getParameterValues("ownerDepartmentIds"), parseErrors);
        if (!parseErrors.isEmpty()) {
            forwardInvalidForm(request, response, parseErrors, ownerIds);
            return;
        }

        TicketSubmission submission = new TicketSubmission(
                request.getParameter("subject"),
                request.getParameter("description"),
                request.getParameter("justification"),
                request.getParameter("impactSummary"),
                requestTypeId,
                categoryId,
                request.getParameter("classificationCode"),
                request.getParameter("priorityCode"),
                receivingDepartmentId,
                ownerIds);
        Map<String, String> validationErrors = TicketSubmissionValidator.validate(submission);
        if (!validationErrors.isEmpty()) {
            forwardInvalidForm(request, response, validationErrors, ownerIds);
            return;
        }

        try {
            var connections = WebSupport.database(getServletContext());
            TicketDao dao = new TicketDao(connections);
            String reference = new TicketSubmissionService(connections, dao).submit(user, access, submission);
            HttpSession session = request.getSession(false);
            session.setAttribute("eitms.ticketCreated", reference);
            response.sendRedirect(request.getContextPath() + "/tickets");
        } catch (TicketSubmissionException exception) {
            forwardInvalidForm(request, response, exception.getFieldErrors(), ownerIds);
        } catch (SecurityException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Ticket submission transaction failed.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The ticket was not submitted. Check that the database and current workflow policies are configured.");
        }
    }

    private void forwardInvalidForm(HttpServletRequest request, HttpServletResponse response,
                                    Map<String, String> errors, Set<Long> selectedOwners)
            throws ServletException, IOException {
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("selectedOwnerDepartments",
                selectedOwners.stream().map(String::valueOf).collect(java.util.stream.Collectors.toUnmodifiableSet()));
        request.setAttribute(WebAttributes.CSRF_TOKEN,
                CsrfTokens.ensure(request.getSession(true)));
        try {
            loadFormData(request, WebSupport.database(getServletContext()));
            request.getRequestDispatcher("/WEB-INF/views/ticket-new.jsp").forward(request, response);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to reload ticket form reference data.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Ticket submission is unavailable because reference data could not be loaded.");
        }
    }

    private static void loadFormData(HttpServletRequest request,
                                    com.eitms.config.DatabaseConnectionProvider connections)
            throws SQLException {
        ReferenceDataDao references = new ReferenceDataDao(connections);
        request.setAttribute("requestTypes", references.requestTypes());
        request.setAttribute("categories", references.categories());
        request.setAttribute("departments", references.departments());
        request.setAttribute("classifications", references.classifications());
        request.setAttribute("priorities", references.priorities());
        request.setAttribute("canSubmit", true);
    }

    private static long parsePositive(String value, String field, Map<String, String> errors) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            long parsed = Long.parseLong(value);
            if (parsed > 0) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
            errors.put(field, "Choose a valid option.");
            return 0;
        }
        errors.put(field, "Choose a valid option.");
        return 0;
    }

    private static Set<Long> parseOwnerIds(String[] values, Map<String, String> errors) {
        Set<Long> ownerIds = new LinkedHashSet<>();
        if (values == null) {
            return ownerIds;
        }
        for (String value : values) {
            try {
                long id = Long.parseLong(value);
                if (id <= 0 || !ownerIds.add(id)) {
                    errors.put("ownerDepartmentIds", "Choose valid, non-duplicate information-owner departments.");
                }
            } catch (NumberFormatException exception) {
                errors.put("ownerDepartmentIds", "Choose valid information-owner departments.");
            }
        }
        return Set.copyOf(ownerIds);
    }
}
