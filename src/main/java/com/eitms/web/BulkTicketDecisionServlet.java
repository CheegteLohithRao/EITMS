package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.model.ApprovalBulkResult;
import com.eitms.model.ApprovalQueueFilter;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.service.HodApprovalService;
import com.eitms.service.HodBulkApprovalService;
import com.eitms.service.WorkflowActionException;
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
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/tickets/bulk-decision")
public final class BulkTicketDecisionServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(BulkTicketDecisionServlet.class.getName());
    private static final String RESULT_ATTRIBUTE = "eitms.bulkApprovalResult";

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser actor = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (actor == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        if (access.departmentsForRole("HOD").isEmpty()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String returnUrl;
        List<HodBulkApprovalService.DecisionItem> selection;
        try {
            returnUrl = buildReturnUrl(request);
            selection = parseSelection(request.getParameterValues("approvalItem"));
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String decision = request.getParameter("decision");
        String remarks = request.getParameter("remarks");
        com.eitms.config.DatabaseConnectionProvider connections;
        try {
            connections = WebSupport.database(getServletContext());
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to initialize the bulk approval service.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Bulk approval is temporarily unavailable because the database configuration is unavailable.");
            return;
        }
        HodWorkflowDao dao = new HodWorkflowDao(connections);
        HodBulkApprovalService service = new HodBulkApprovalService(
                connections, dao, new HodApprovalService(connections, dao));
        try {
            ApprovalBulkResult result = service.decide(actor, access, selection, decision, remarks, returnUrl);
            HttpSession session = request.getSession(false);
            if (session == null) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
            session.setAttribute(RESULT_ATTRIBUTE, result);
            response.sendRedirect(returnUrl);
        } catch (SecurityException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } catch (WorkflowActionException exception) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.setAttribute("eitms.workflowError", exception.getMessage());
            }
            response.sendRedirect(returnUrl);
        }
    }

    private static List<HodBulkApprovalService.DecisionItem> parseSelection(String[] values) {
        if (values == null) {
            return List.of();
        }
        if (values.length > HodBulkApprovalService.MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("A bulk decision can contain at most 50 tickets.");
        }
        List<HodBulkApprovalService.DecisionItem> items = new ArrayList<>(values.length);
        for (String value : values) {
            if (value == null || !value.matches("[1-9][0-9]*,[1-9][0-9]*,[1-9][0-9]*")) {
                throw new IllegalArgumentException("Invalid approval selection.");
            }
            String[] parts = value.split(",", -1);
            try {
                items.add(new HodBulkApprovalService.DecisionItem(
                        Long.parseLong(parts[0]), Long.parseLong(parts[1]), Integer.parseInt(parts[2])));
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid approval selection.", exception);
            }
        }
        return List.copyOf(items);
    }

    private static String buildReturnUrl(HttpServletRequest request) {
        String pageValue = request.getParameter("returnPage");
        int page = 1;
        if (pageValue != null && !pageValue.isBlank()) {
            try {
                page = Integer.parseInt(pageValue.trim());
                if (page < 1 || page > 100000) {
                    throw new IllegalArgumentException("Invalid approval queue page.");
                }
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid approval queue page.", exception);
            }
        }
        ApprovalQueueFilter filter = ApprovalQueueFilter.from(
                request.getParameter("returnQ"),
                request.getParameter("returnRequester"),
                request.getParameter("returnPriority"),
                request.getParameter("returnStatus"),
                request.getParameter("returnRequestTypeId"),
                request.getParameter("returnSubmittedDate"));
        StringBuilder url = new StringBuilder(request.getContextPath())
                .append("/approvals?page=").append(page);
        appendParameter(url, "q", filter.ticketNumber());
        appendParameter(url, "requester", filter.requester());
        appendParameter(url, "priority", filter.priority());
        appendParameter(url, "status", filter.status());
        appendParameter(url, "requestTypeId", filter.requestTypeId() > 0
                ? Long.toString(filter.requestTypeId()) : "");
        appendParameter(url, "submittedDate", filter.submittedDate());
        return url.toString();
    }

    private static void appendParameter(StringBuilder url, String name, String value) {
        url.append('&')
                .append(URLEncoder.encode(name, StandardCharsets.UTF_8))
                .append('=')
                .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
    }
}
