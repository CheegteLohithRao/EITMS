package com.eitms.web;

import com.eitms.dao.HodWorkflowDao;
import com.eitms.dao.TechnicianWorkflowDao;
import com.eitms.dao.TicketDao;
import com.eitms.dao.RequesterWorkflowDao;
import com.eitms.dao.SlaManagementDao;
import com.eitms.dao.PriorityInterruptionDao;
import com.eitms.model.TicketDetail;
import com.eitms.model.TicketWorkflowContext;
import com.eitms.security.AccessContext;
import com.eitms.security.CsrfTokens;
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
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/tickets/view")
public final class TicketDetailServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(TicketDetailServlet.class.getName());


    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        long ticketId;
        try {
            ticketId = Long.parseLong(request.getParameter("id"));
            if (ticketId <= 0) {
                throw new NumberFormatException("Ticket ID must be positive.");
            }
        } catch (NumberFormatException exception) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        SessionUser user = WebSupport.currentUser(request);
        AccessContext access = WebSupport.accessContext(request);
        if (user == null || access == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        try {
            var connections = WebSupport.database(getServletContext());
            TicketDao dao = new TicketDao(connections);
            TicketDetail detail = dao.findVisibleTicket(
                    ticketId, TicketVisibility.from(user.getUserId(), access));
            if (detail == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            Set<Long> hodDepartments = access.departmentsForRole("HOD");
            HodWorkflowDao hodDao = new HodWorkflowDao(connections);
            TicketWorkflowContext workflow = hodDao.findWorkflowContext(ticketId, hodDepartments);
            TechnicianWorkflowDao technicianDao = new TechnicianWorkflowDao(connections);
            var technicianDetails = technicianDao.findDetails(ticketId, user.getUserId(), access);

            boolean canApprovePendingStage = workflow != null && workflow.getPendingStageId() != null;
            boolean isReceivingHodForTicket = workflow != null
                    && hodDepartments.contains(workflow.getReceivingDepartmentId());
            boolean physicalGateSatisfied = !detail.getSummary().isPhysicalDocumentRequired()
                    || "SATISFIED".equals(detail.getSummary().getPhysicalGateStatus());
            boolean canAssign = isReceivingHodForTicket
                    && "APPROVED".equals(detail.getSummary().getStatus())
                    && physicalGateSatisfied;
            RequesterWorkflowDao requesterDao = new RequesterWorkflowDao(connections);
            boolean isRequester = requesterDao.isRequester(ticketId, user.getUserId());
            boolean canVerifyRequester = isRequester
                    && "PENDING_VERIFICATION".equals(detail.getSummary().getStatus());
            boolean canReopenTicket = "CLOSED".equals(detail.getSummary().getStatus())
                    && (isRequester
                            || access.hasOrganizationRole("ADMIN")
                            || isReceivingHodForTicket);
            SlaManagementDao slaDao = new SlaManagementDao(connections);
            var slaStatus = slaDao.loadTicketSla(ticketId);

            request.setAttribute("ticket", detail);
            request.setAttribute("history", dao.history(ticketId));
            request.setAttribute("workflow", workflow);
            request.setAttribute("technicianDetails", technicianDetails);
            request.setAttribute("activePriorityInterruption",
                    new PriorityInterruptionDao(connections).hasActiveInterruption(ticketId));
            request.setAttribute("attachments", hodDao.findAttachments(ticketId));
            request.setAttribute("approvalDecisions", hodDao.findApprovalDecisions(ticketId));
            request.setAttribute("canApprovePendingStage", canApprovePendingStage);
            request.setAttribute("isReceivingHodForTicket", isReceivingHodForTicket);
            request.setAttribute("physicalGateSatisfied", physicalGateSatisfied);
            request.setAttribute("canAssign", canAssign);
            request.setAttribute("eligibleAssignees",
                    canAssign ? hodDao.findEligibleAssignees(workflow.getReceivingDepartmentId()) : List.of());
            request.setAttribute("canSubmit", access.canSubmitFor(user.getHomeDepartmentId()));
            request.setAttribute("canVerifyRequester", canVerifyRequester);
            request.setAttribute("canReopenTicket", canReopenTicket);
            request.setAttribute("slaStatus", slaStatus);
            request.setAttribute("isOrganizationAdmin",
                    access.hasOrganizationRole("ADMIN"));
            request.setAttribute(WebAttributes.CSRF_TOKEN, CsrfTokens.ensure(request.getSession(true)));

            HttpSession session = request.getSession(false);
            if (session != null) {
                Object success = session.getAttribute("eitms.workflowSuccess");
                if (success instanceof String msg) {
                    request.setAttribute("workflowSuccess", msg);
                    session.removeAttribute("eitms.workflowSuccess");
                }
                Object error = session.getAttribute("eitms.workflowError");
                if (error instanceof String msg) {
                    request.setAttribute("workflowError", msg);
                    session.removeAttribute("eitms.workflowError");
                }
            }

            request.getRequestDispatcher("/WEB-INF/views/ticket-detail.jsp").forward(request, response);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to load authorized ticket detail.", exception);
            WebSupport.forwardError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Ticket details are temporarily unavailable because the database could not be reached.");
        }
    }
}
