<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Technician dashboard"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading d-flex align-items-start justify-content-between flex-wrap gap-3">
    <div>
        <p class="eyebrow mb-2">Technician workspace</p>
        <h1 class="mb-2">Assigned work</h1>
        <p>Manage only tickets currently assigned to you in your authorized departments.</p>
    </div>
    <a class="btn btn-primary" href="${pageContext.request.contextPath}/technician/tickets">Open assigned ticket queue</a>
</section>

<section class="row g-3 mb-4" aria-label="Technician assignment summary">
    <div class="col-6 col-lg-3"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/technician/tickets?status=ASSIGNED&amp;assignmentState=NEW"><div class="stat-card h-100"><div class="stat-label">Newly assigned</div><div class="stat-value"><c:out value="${technicianStats.newlyAssigned}"/></div></div></a></div>
    <div class="col-6 col-lg-3"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/technician/tickets?status=ASSIGNED&amp;assignmentState=ACCEPTED"><div class="stat-card h-100"><div class="stat-label">Accepted · awaiting work</div><div class="stat-value"><c:out value="${technicianStats.acceptedAwaitingWork}"/></div></div></a></div>
    <div class="col-6 col-lg-3"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/technician/tickets?status=IN_PROGRESS"><div class="stat-card h-100"><div class="stat-label">In progress</div><div class="stat-value"><c:out value="${technicianStats.inProgress}"/></div></div></a></div>
    <div class="col-6 col-lg-3"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/technician/tickets?status=ON_HOLD"><div class="stat-card h-100"><div class="stat-label">On hold</div><div class="stat-value"><c:out value="${technicianStats.onHold}"/></div></div></a></div>
    <div class="col-6 col-lg-3"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/technician/tickets?status=RESOLVED"><div class="stat-card h-100"><div class="stat-label">Resolved · awaiting verification</div><div class="stat-value"><c:out value="${technicianStats.resolvedAwaitingVerification}"/></div></div></a></div>
    <div class="col-6 col-lg-3"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/technician/tickets?priority=P1"><div class="stat-card h-100"><div class="stat-label">P1 critical</div><div class="stat-value"><c:out value="${technicianStats.criticalAssignments}"/></div></div></a></div>
    <div class="col-6 col-lg-3"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/technician/tickets?priority=P2"><div class="stat-card h-100"><div class="stat-label">P2 high priority</div><div class="stat-value"><c:out value="${technicianStats.highAssignments}"/></div></div></a></div>
    <div class="col-6 col-lg-3"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/technician/tickets?overdue=true"><div class="stat-card h-100"><div class="stat-label">Overdue assignments</div><div class="stat-value"><c:out value="${technicianStats.overdue}"/></div></div></a></div>
</section>

<section class="content-card mb-4">
    <h2 class="h5 mb-3">Priority interruptions</h2>
    <c:choose><c:when test="${empty interruptionHistory}">
        <p class="text-secondary mb-0">No priority interruptions have been recorded.</p>
    </c:when><c:otherwise>
        <div class="table-responsive"><table class="table table-hover align-middle mb-0">
            <thead><tr><th>Interrupted ticket</th><th>Priority ticket</th><th>Reason</th><th>Started</th><th>State</th><th>Action</th></tr></thead>
            <tbody><c:forEach var="item" items="${interruptionHistory}"><tr>
                <td><a href="${pageContext.request.contextPath}/tickets/view?id=${item.pausedTicketId}"><c:out value="${item.pausedTicketNumber}"/></a> <span class="badge text-bg-secondary"><c:out value="${item.pausedPriority}"/></span></td>
                <td><a href="${pageContext.request.contextPath}/tickets/view?id=${item.higherPriorityTicketId}"><c:out value="${item.higherTicketNumber}"/></a> <span class="badge text-bg-danger"><c:out value="${item.higherPriority}"/></span></td>
                <td><c:out value="${item.reason}"/></td><td><c:out value="${item.startedAt}"/></td>
                <td><c:out value="${item.status}"/><c:if test="${not empty item.resolvedAt}"> · Higher ticket resolved <c:out value="${item.resolvedAt}"/></c:if></td>
                <td><c:if test="${item.active and not empty item.resolvedAt}"><form method="post" action="${pageContext.request.contextPath}/technician/action" class="d-flex gap-2">
                    <input type="hidden" name="_csrf" value="<c:out value='${sessionScope["eitms.csrfToken"]}'/>">
                    <input type="hidden" name="action" value="RESUME_INTERRUPTED"><input type="hidden" name="ticketId" value="${item.pausedTicketId}">
                    <input class="form-control form-control-sm" name="remark" maxlength="2000" placeholder="Resumption note" required>
                    <button class="btn btn-primary btn-sm" type="submit">Resume</button>
                </form></c:if><c:if test="${item.active and empty item.resolvedAt}"><span class="text-secondary">Waiting for higher priority ticket</span></c:if></td>
            </tr></c:forEach></tbody>
        </table></div>
    </c:otherwise></c:choose>
</section>

<section class="content-card">
    <h2 class="h5 mb-3">Recent work activity</h2>
    <c:choose>
        <c:when test="${empty recentWorkActivity}">
            <p class="text-secondary mb-0">No work log activity is recorded for your assignments yet.</p>
        </c:when>
        <c:otherwise>
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0">
                    <thead><tr><th>Ticket</th><th>Work update</th><th>Recorded</th></tr></thead>
                    <tbody>
                    <c:forEach var="log" items="${recentWorkActivity}">
                        <tr>
                            <td><a class="ticket-link" href="${pageContext.request.contextPath}/technician/tickets?reference=${log.ticketNumber}"><c:out value="${log.ticketNumber}"/></a></td>
                            <td class="text-break"><c:out value="${log.workSummary}"/></td>
                            <td><c:out value="${log.recordedAt}"/></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </div>
        </c:otherwise>
    </c:choose>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
