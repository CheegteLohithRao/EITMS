<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Assigned tickets"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading d-flex align-items-start justify-content-between flex-wrap gap-3">
    <div><p class="eyebrow mb-2">Technician workspace</p><h1 class="mb-2">Assigned tickets</h1><p>Your queue includes only active assignments within your technician role scope.</p></div>
    <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/technician">Back to technician dashboard</a>
</section>

<section class="content-card">
    <form method="get" action="${pageContext.request.contextPath}/technician/tickets" class="row g-3 align-items-end mb-4">
        <div class="col-12 col-md-3">
            <label class="form-label" for="reference">Ticket reference</label>
            <input class="form-control" id="reference" name="reference" maxlength="40" value="<c:out value='${filter.ticketReference}'/>">
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="status">Status</label>
            <select class="form-select" id="status" name="status">
                <option value="">All active statuses</option>
                <c:forEach var="status" items="${['ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION','REOPENED']}">
                    <option value="<c:out value='${status}'/>" <c:if test="${filter.status eq status}">selected</c:if>><c:out value="${status}"/></option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="priority">Priority</label>
            <select class="form-select" id="priority" name="priority">
                <option value="">All priorities</option>
                <c:forEach var="priority" items="${['P1','P2','P3','P4']}">
                    <option value="<c:out value='${priority}'/>" <c:if test="${filter.priority eq priority}">selected</c:if>><c:out value="${priority}"/></option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="assignedDate">Assignment date</label>
            <input class="form-control" id="assignedDate" name="assignedDate" type="date" value="<c:out value='${filter.assignedDate}'/>">
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="assignmentState">Acknowledgement</label>
            <select class="form-select" id="assignmentState" name="assignmentState">
                <option value="">All</option>
                <option value="NEW" <c:if test="${filter.assignmentState eq 'NEW'}">selected</c:if>>Not accepted</option>
                <option value="ACCEPTED" <c:if test="${filter.assignmentState eq 'ACCEPTED'}">selected</c:if>>Accepted</option>
            </select>
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="overdue">SLA</label>
            <select class="form-select" id="overdue" name="overdue">
                <option value="">All</option>
                <option value="true" <c:if test="${filter.overdue eq true}">selected</c:if>>Overdue</option>
                <option value="false" <c:if test="${filter.overdue eq false}">selected</c:if>>Within deadline</option>
            </select>
        </div>
        <div class="col-12 d-flex gap-2">
            <button class="btn btn-primary" type="submit">Apply filters</button>
            <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/technician/tickets">Clear</a>
        </div>
    </form>

    <div class="d-flex justify-content-between align-items-center mb-2">
        <span class="form-hint"><c:out value="${ticketPage.totalRecords}"/> assigned tickets</span>
        <span class="form-hint">Page <c:out value="${ticketPage.currentPage}"/> of <c:out value="${ticketPage.totalPages}"/></span>
    </div>
    <div class="table-responsive">
        <table class="table table-hover align-middle mb-0">
            <thead>
            <tr><th>Reference</th><th>Subject</th><th>Requesting department</th><th>Priority / classification</th><th>Request type</th><th>Assigned</th><th>Status</th><th>SLA deadline</th><th>Time</th></tr>
            </thead>
            <tbody>
            <c:forEach var="ticket" items="${ticketPage.items}">
                <tr>
                    <td><a class="ticket-link" href="${pageContext.request.contextPath}/tickets/view?id=${ticket.ticketId}"><c:out value="${ticket.ticketNumber}"/></a></td>
                    <td><c:out value="${ticket.subject}"/></td>
                    <td><c:out value="${ticket.requestingDepartment}"/></td>
                    <td><c:out value="${ticket.priority}"/> / <c:out value="${ticket.classification}"/></td>
                    <td><c:out value="${ticket.requestType}"/></td>
                    <td><c:out value="${ticket.assignedAt}"/></td>
                    <td>
                        <c:out value="${ticket.status}"/>
                        <c:if test="${ticket.status eq 'ASSIGNED'}">
                            <span class="badge text-bg-light border"><c:choose><c:when test="${ticket.accepted}">Accepted</c:when><c:otherwise>New</c:otherwise></c:choose></span>
                        </c:if>
                    </td>
                    <td><c:choose><c:when test="${not empty ticket.slaDeadline}"><c:out value="${ticket.slaDeadline}"/></c:when><c:otherwise>Not configured</c:otherwise></c:choose></td>
                    <td><span class="${ticket.overdue ? 'text-danger fw-semibold' : 'text-secondary'}"><c:out value="${ticket.slaTimeLabel}"/></span></td>
                </tr>
            </c:forEach>
            <c:if test="${empty ticketPage.items}">
                <tr><td colspan="9" class="text-center text-secondary py-4">No matching active assignments were found.</td></tr>
            </c:if>
            </tbody>
        </table>
    </div>
    <c:if test="${ticketPage.totalPages gt 1}">
        <nav class="d-flex justify-content-between mt-3" aria-label="Technician ticket pages">
            <c:url var="previousUrl" value="/technician/tickets">
                <c:param name="page" value="${ticketPage.previousPage}"/>
                <c:param name="reference" value="${filter.ticketReference}"/>
                <c:param name="status" value="${filter.status}"/>
                <c:param name="priority" value="${filter.priority}"/>
                <c:param name="assignedDate" value="${filter.assignedDate}"/>
                <c:param name="assignmentState" value="${filter.assignmentState}"/>
                <c:param name="overdue" value="${filter.overdue}"/>
            </c:url>
            <c:url var="nextUrl" value="/technician/tickets">
                <c:param name="page" value="${ticketPage.nextPage}"/>
                <c:param name="reference" value="${filter.ticketReference}"/>
                <c:param name="status" value="${filter.status}"/>
                <c:param name="priority" value="${filter.priority}"/>
                <c:param name="assignedDate" value="${filter.assignedDate}"/>
                <c:param name="assignmentState" value="${filter.assignmentState}"/>
                <c:param name="overdue" value="${filter.overdue}"/>
            </c:url>
            <a class="btn btn-outline-secondary btn-sm ${not ticketPage.hasPrevious ? 'disabled' : ''}" href="${previousUrl}" aria-disabled="${not ticketPage.hasPrevious}">Previous</a>
            <a class="btn btn-outline-secondary btn-sm ${not ticketPage.hasNext ? 'disabled' : ''}" href="${nextUrl}" aria-disabled="${not ticketPage.hasNext}">Next</a>
        </nav>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
