package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.ReferenceDataDao;
import com.eitms.model.ApprovalQueueFilter;
import com.eitms.model.ApprovalBulkResult;
import com.eitms.security.AccessContext;
import com.eitms.security.CsrfTokens;
import com.eitms.security.SessionUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/approvals")
public final class ApprovalQueueServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(ApprovalQueueServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        Set<Long> hodDepartments = access.departmentsForRole("HOD");
        if (hodDepartments.isEmpty()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        try {
            int page = parsePage(request.getParameter("page"));
            ApprovalQueueFilter filter = ApprovalQueueFilter.from(
                    request.getParameter("q"),
                    request.getParameter("requester"),
                    request.getParameter("priority"),
                    request.getParameter("status"),
                    request.getParameter("requestTypeId"),
                    request.getParameter("submittedDate"));

            var connections = WebSupport.database(getServletContext());
            HodWorkflowDao dao = new HodWorkflowDao(connections);
            ReferenceDataDao refDao = new ReferenceDataDao(connections);

            request.setAttribute("approvalPage", dao.findApprovalQueue(hodDepartments, filter, page));
            request.setAttribute("filter", filter);
            request.setAttribute("requestTypes", refDao.requestTypes());
            request.setAttribute("canSubmit", access.canSubmitFor(user.getHomeDepartmentId()));
            request.setAttribute("isHod", true);
            HttpSession session = request.getSession(true);
            request.setAttribute(WebAttributes.CSRF_TOKEN, CsrfTokens.ensure(session));
            if (session != null) {
                Object success = session.getAttribute("eitms.workflowSuccess");
                if (success instanceof String message) {
                    request.setAttribute("workflowSuccess", message);
                    session.removeAttribute("eitms.workflowSuccess");
                }
                Object error = session.getAttribute("eitms.workflowError");
                if (error instanceof String message) {
                    request.setAttribute("workflowError", message);
                    session.removeAttribute("eitms.workflowError");
                }
                Object bulkResult = session.getAttribute("eitms.bulkApprovalResult");
                if (bulkResult instanceof ApprovalBulkResult result) {
                    request.setAttribute("bulkResult", result);
                    session.removeAttribute("eitms.bulkApprovalResult");
                }
            }
            request.getRequestDispatcher("/WEB-INF/views/approvals.jsp").forward(request, response);
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load HoD approval queue.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The approval queue is temporarily unavailable because the database could not be reached.");
        }
    }

    private static int parsePage(String value) {
        if (value == null || value.isBlank()) {
            return 1;
        }
        try {
            int page = Integer.parseInt(value.trim());
            if (page < 1 || page > 100000) {
                throw new IllegalArgumentException("Page out of range.");
            }
            return page;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid page number.", exception);
        }
    }
}
