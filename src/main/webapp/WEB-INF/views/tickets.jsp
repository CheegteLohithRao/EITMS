<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Tickets"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading d-flex align-items-start justify-content-between flex-wrap gap-3">
    <div><p class="eyebrow mb-2">Work queue</p><h1 class="mb-2">Tickets</h1><p>Only tickets within your active role scope are shown.</p></div>
    <c:if test="${canSubmit}"><a class="btn btn-primary" href="${pageContext.request.contextPath}/tickets/new">Submit a ticket</a></c:if>
</section>

<c:if test="${not empty createdReference}">
    <div class="alert alert-success" role="status">
        Ticket <strong><c:out value="${createdReference}"/></strong> was submitted successfully.
    </div>
</c:if>

<c:if test="${not empty pendingVerifications}">
    <section class="content-card mb-4">
        <h2 class="h5 mb-3">Resolutions awaiting verification</h2>
        <div class="table-responsive">
            <table class="table table-hover mb-0">
                <thead><tr><th>Reference</th><th>Subject</th><th>Receiving department</th><th>Status</th></tr></thead>
                <tbody>
                <c:forEach var="ticket" items="${pendingVerifications}">
                    <c:url var="ticketUrl" value="/tickets/view"><c:param name="id" value="${ticket.ticketId}"/></c:url>
                    <tr>
                        <td><a class="ticket-link" href="${ticketUrl}"><c:out value="${ticket.ticketNumber}"/></a></td>
                        <td><c:out value="${ticket.subject}"/></td>
                        <td><c:out value="${ticket.receivingDepartment}"/></td>
                        <td><c:out value="${ticket.status}"/></td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </div>
    </section>
</c:if>

<section class="content-card">
    <form method="get" action="${pageContext.request.contextPath}/tickets" class="row g-3 align-items-end mb-4">
        <div class="col-12 col-md-5">
            <label class="form-label" for="q">Reference or subject</label>
            <input class="form-control" id="q" name="q" maxlength="100" value="<c:out value='${filter.search}'/>">
        </div>
        <div class="col-6 col-md-3">
            <label class="form-label" for="status">Status</label>
            <select class="form-select" id="status" name="status">
                <option value="">All statuses</option>
                <c:forEach var="status" items="${['DRAFT','SUBMITTED','PENDING_HOD_APPROVAL','APPROVED','REJECTED','ASSIGNED','IN_PROGRESS','ON_HOLD','RESOLVED','PENDING_VERIFICATION','CLOSED','REOPENED']}">
                    <option value="<c:out value='${status}'/>" <c:if test="${filter.status eq status}">selected</c:if>><c:out value="${status}"/></option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="priority">Priority</label>
            <select class="form-select" id="priority" name="priority">
                <option value="">All</option>
                <c:forEach var="priority" items="${['P1','P2','P3','P4']}">
                    <option value="<c:out value='${priority}'/>" <c:if test="${filter.priority eq priority}">selected</c:if>><c:out value="${priority}"/></option>
                </c:forEach>
            </select>
        </div>
        <div class="col-12 col-md-2 d-flex gap-2">
            <button class="btn btn-primary flex-grow-1" type="submit">Filter</button>
            <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/tickets">Clear</a>
        </div>
    </form>
    <div class="d-flex justify-content-between align-items-center mb-2">
        <span class="form-hint"><c:out value="${ticketPage.totalRecords}"/> matching tickets</span>
        <span class="form-hint">Page <c:out value="${ticketPage.currentPage}"/> of <c:out value="${ticketPage.totalPages}"/></span>
    </div>
    <div class="table-responsive">
        <table class="table table-hover align-middle mb-0">
            <thead><tr><th>Reference</th><th>Subject</th><th>Request type</th><th>Priority</th><th>Status</th><th>Receiving department</th><th>Physical gate</th></tr></thead>
            <tbody>
            <c:forEach var="ticket" items="${ticketPage.items}">
                <c:url var="ticketUrl" value="/tickets/view">
                    <c:param name="id" value="${ticket.ticketId}"/>
                </c:url>
                <tr>
                    <td><a class="ticket-link" href="${ticketUrl}"><c:out value="${ticket.ticketNumber}"/></a></td>
                    <td><c:out value="${ticket.subject}"/></td>
                    <td><c:out value="${ticket.requestType}"/></td>
                    <td><span class="badge text-bg-light border"><c:out value="${ticket.priority}"/></span></td>
                    <td><c:out value="${ticket.status}"/></td>
                    <td><c:out value="${ticket.receivingDepartment}"/></td>
                    <td>
                        <c:choose>
                            <c:when test="${ticket.physicalDocumentRequired}"><c:out value="${ticket.physicalGateStatus}"/></c:when>
                            <c:otherwise>Not required</c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty ticketPage.items}">
                <tr><td colspan="7" class="text-center text-secondary py-4">No matching tickets are visible.</td></tr>
            </c:if>
            </tbody>
        </table>
    </div>
    <c:if test="${ticketPage.totalPages gt 1}">
        <nav class="d-flex justify-content-between mt-3" aria-label="Ticket pages">
            <c:url var="previousUrl" value="/tickets">
                <c:param name="page" value="${ticketPage.previousPage}"/>
                <c:param name="q" value="${filter.search}"/>
                <c:param name="status" value="${filter.status}"/>
                <c:param name="priority" value="${filter.priority}"/>
            </c:url>
            <c:url var="nextUrl" value="/tickets">
                <c:param name="page" value="${ticketPage.nextPage}"/>
                <c:param name="q" value="${filter.search}"/>
                <c:param name="status" value="${filter.status}"/>
                <c:param name="priority" value="${filter.priority}"/>
            </c:url>
            <a class="btn btn-outline-secondary btn-sm ${not ticketPage.hasPrevious ? 'disabled' : ''}" href="${previousUrl}" aria-disabled="${not ticketPage.hasPrevious}">Previous</a>
            <a class="btn btn-outline-secondary btn-sm ${not ticketPage.hasNext ? 'disabled' : ''}" href="${nextUrl}" aria-disabled="${not ticketPage.hasNext}">Next</a>
        </nav>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
