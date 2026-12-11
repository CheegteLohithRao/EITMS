<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Dashboard"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading d-flex align-items-start justify-content-between flex-wrap gap-3">
    <div>
        <p class="eyebrow mb-2">Overview</p>
        <h1 class="mb-2">Welcome, <c:out value="${requestScope['eitms.currentUser'].fullName}"/></h1>
        <p>
            <c:choose>
                <c:when test="${isOrganizationAdmin}">Organisation-wide ticket overview.</c:when>
                <c:otherwise>
                    Department-scoped information for
                    <c:out value="${requestScope['eitms.currentUser'].homeDepartmentName}"/>.
                </c:otherwise>
            </c:choose>
        </p>
    </div>
    <c:if test="${canSubmit}">
        <a class="btn btn-primary" href="${pageContext.request.contextPath}/tickets/new">Submit a ticket</a>
    </c:if>
</section>

<section class="row g-3 mb-4" aria-label="Ticket totals">
    <div class="col-6 col-lg-3"><div class="stat-card"><div class="stat-label">Visible tickets</div><div class="stat-value"><c:out value="${stats.total}"/></div></div></div>
    <div class="col-6 col-lg-3"><div class="stat-card"><div class="stat-label">Awaiting approval</div><div class="stat-value"><c:out value="${stats.pendingApproval}"/></div></div></div>
    <div class="col-6 col-lg-3"><div class="stat-card"><div class="stat-label">In progress</div><div class="stat-value"><c:out value="${stats.inProgress}"/></div></div></div>
    <div class="col-6 col-lg-3"><div class="stat-card"><div class="stat-label">Past effective SLA</div><div class="stat-value"><c:out value="${stats.overdue}"/></div></div></div>
</section>

<c:if test="${isTechnician}">
    <section class="content-card mb-4">
        <div class="d-flex align-items-center justify-content-between flex-wrap gap-2">
            <div>
                <h2 class="h5 mb-1">Technician workbench</h2>
                <p class="text-secondary mb-0">Review assigned work, record progress and submit resolutions.</p>
            </div>
            <a class="btn btn-primary" href="${pageContext.request.contextPath}/technician">Open technician dashboard</a>
        </div>
    </section>
</c:if>

<section class="content-card mb-4">
    <div class="d-flex align-items-center justify-content-between flex-wrap gap-2 mb-3">
        <h2 class="h5 mb-0">Your active role assignments</h2>
        <a class="text-link" href="${pageContext.request.contextPath}/tickets">Browse visible tickets</a>
    </div>
    <div class="d-flex flex-wrap gap-2">
        <c:forEach var="role" items="${roleAssignments}">
            <span class="badge text-bg-light border text-dark">
                <c:out value="${role.roleCode}"/>
                <c:choose>
                    <c:when test="${role.scopeType eq 'ORGANIZATION'}"> &middot; organisation</c:when>
                    <c:otherwise> &middot; department <c:out value="${role.departmentId}"/></c:otherwise>
                </c:choose>
            </span>
        </c:forEach>
    </div>
</section>

<c:if test="${not empty hodStats}">
    <section class="content-card mb-4">
        <div class="d-flex align-items-center justify-content-between flex-wrap gap-2 mb-3">
            <h2 class="h5 mb-0">HoD department overview</h2>
            <div class="d-flex flex-wrap gap-2">
                <a class="btn btn-outline-primary btn-sm" href="${pageContext.request.contextPath}/approvals">Approval queue</a>
                <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/tickets?priority=P1">P1 Critical</a>
                <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/tickets?priority=P2">P2 High</a>
            </div>
        </div>
        <div class="row g-3">
            <div class="col-6 col-md-4 col-lg"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/approvals"><div class="stat-card h-100"><div class="stat-label">Pending approvals</div><div class="stat-value"><c:out value="${hodStats.pendingApprovals}"/></div></div></a></div>
            <div class="col-6 col-md-4 col-lg"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/tickets?status=APPROVED"><div class="stat-card h-100"><div class="stat-label">Approved (unassigned)</div><div class="stat-value"><c:out value="${hodStats.approvedUnassigned}"/></div></div></a></div>
            <div class="col-6 col-md-4 col-lg"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/tickets?status=ASSIGNED"><div class="stat-card h-100"><div class="stat-label">Assigned in dept</div><div class="stat-value"><c:out value="${hodStats.assignedInDepartment}"/></div></div></a></div>
            <div class="col-6 col-md-4 col-lg"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/tickets?status=REJECTED"><div class="stat-card h-100"><div class="stat-label">Rejected</div><div class="stat-value"><c:out value="${hodStats.rejected}"/></div></div></a></div>
            <div class="col-6 col-md-4 col-lg"><a class="text-decoration-none text-dark" href="${pageContext.request.contextPath}/tickets?priority=P1"><div class="stat-card h-100"><div class="stat-label">Critical &amp; High</div><div class="stat-value"><c:out value="${hodStats.criticalAndHigh}"/></div></div></a></div>
        </div>
    </section>
</c:if>

<c:if test="${not empty pendingApprovals}">
    <section class="content-card mb-4">
        <h2 class="h5 mb-3">Pending department approvals</h2>
        <p class="form-hint">Open any ticket below to review details and record your approval or rejection decision.</p>
        <div class="table-responsive">
            <table class="table table-hover mb-0">
                <thead><tr><th>Reference</th><th>Subject</th><th>Department</th><th>Stage</th></tr></thead>
                <tbody>
                <c:forEach var="ticket" items="${pendingApprovals}">
                    <c:url var="ticketUrl" value="/tickets/view">
                        <c:param name="id" value="${ticket.ticketId}"/>
                    </c:url>
                    <tr>
                        <td><a class="ticket-link" href="${ticketUrl}"><c:out value="${ticket.ticketNumber}"/></a></td>
                        <td><c:out value="${ticket.subject}"/></td>
                        <td><c:out value="${ticket.requestingDepartment}"/></td>
                        <td><c:out value="${ticket.approvalStage}"/></td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>
    </section>
</c:if>

<c:if test="${not empty assignedTickets}">
    <section class="content-card mb-4">
        <h2 class="h5 mb-3">Currently assigned to you</h2>
        <div class="table-responsive">
            <table class="table table-hover mb-0">
                <thead><tr><th>Reference</th><th>Subject</th><th>Status</th><th>Priority</th></tr></thead>
                <tbody>
                <c:forEach var="ticket" items="${assignedTickets}">
                    <c:url var="ticketUrl" value="/tickets/view">
                        <c:param name="id" value="${ticket.ticketId}"/>
                    </c:url>
                    <tr>
                        <td><a class="ticket-link" href="${ticketUrl}"><c:out value="${ticket.ticketNumber}"/></a></td>
                        <td><c:out value="${ticket.subject}"/></td>
                        <td><c:out value="${ticket.status}"/></td>
                        <td><c:out value="${ticket.priority}"/></td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>
    </section>
</c:if>

<section class="content-card">
    <h2 class="h5 mb-3">Recently updated visible tickets</h2>
    <c:choose>
        <c:when test="${empty recentTickets}">
            <p class="text-secondary mb-0">No tickets are currently visible to this account.</p>
        </c:when>
        <c:otherwise>
            <div class="table-responsive">
                <table class="table table-hover mb-0">
                    <thead><tr><th>Reference</th><th>Subject</th><th>Status</th><th>Updated</th></tr></thead>
                    <tbody>
                    <c:forEach var="ticket" items="${recentTickets}" end="4">
                        <c:url var="ticketUrl" value="/tickets/view">
                            <c:param name="id" value="${ticket.ticketId}"/>
                        </c:url>
                        <tr>
                            <td><a class="ticket-link" href="${ticketUrl}"><c:out value="${ticket.ticketNumber}"/></a></td>
                            <td><c:out value="${ticket.subject}"/></td>
                            <td><c:out value="${ticket.status}"/></td>
                            <td><c:out value="${ticket.updatedAt}"/></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </div>
        </c:otherwise>
    </c:choose>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
