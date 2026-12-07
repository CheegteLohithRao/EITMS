<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Approval queue"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading d-flex align-items-start justify-content-between flex-wrap gap-3">
    <div>
        <p class="eyebrow mb-2">Department HoD review</p>
        <h1 class="mb-2">Approval queue</h1>
        <p>Tickets requiring or previously decided within your authorised department scope.</p>
    </div>
    <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/dashboard">Back to dashboard</a>
</section>

<c:if test="${not empty workflowSuccess}">
    <div class="alert alert-success" role="status"><c:out value="${workflowSuccess}"/></div>
</c:if>
<c:if test="${not empty workflowError}">
    <div class="alert alert-danger" role="alert"><c:out value="${workflowError}"/></div>
</c:if>

<section class="content-card">
    <form method="get" action="${pageContext.request.contextPath}/approvals" class="row g-3 align-items-end mb-4">
        <div class="col-12 col-md-3">
            <label class="form-label" for="q">Ticket reference</label>
            <input class="form-control" id="q" name="q" maxlength="40" value="<c:out value='${filter.ticketNumber}'/>">
        </div>
        <div class="col-12 col-md-3">
            <label class="form-label" for="requester">Requester</label>
            <input class="form-control" id="requester" name="requester" maxlength="100" value="<c:out value='${filter.requester}'/>">
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="priority">Priority</label>
            <select class="form-select" id="priority" name="priority">
                <option value="">All</option>
                <c:forEach var="prio" items="${['P1','P2','P3','P4']}">
                    <option value="<c:out value='${prio}'/>" <c:if test="${filter.priority eq prio}">selected</c:if>><c:out value="${prio}"/></option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="status">Stage status</label>
            <select class="form-select" id="status" name="status">
                <option value="">Pending (default)</option>
                <c:forEach var="st" items="${['PENDING','APPROVED','REJECTED']}">
                    <option value="<c:out value='${st}'/>" <c:if test="${filter.status eq st}">selected</c:if>><c:out value="${st}"/></option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-md-2">
            <label class="form-label" for="requestTypeId">Request type</label>
            <select class="form-select" id="requestTypeId" name="requestTypeId">
                <option value="">All types</option>
                <c:forEach var="rt" items="${requestTypes}">
                    <option value="<c:out value='${rt.value}'/>" <c:if test="${filter.requestTypeId.toString() eq rt.value}">selected</c:if>><c:out value="${rt.label}"/></option>
                </c:forEach>
            </select>
        </div>
        <div class="col-6 col-md-3">
            <label class="form-label" for="submittedDate">Submission date</label>
            <input class="form-control" id="submittedDate" name="submittedDate" type="date" value="<c:out value='${filter.submittedDate}'/>">
        </div>
        <div class="col-12 col-md-3 d-flex gap-2">
            <button class="btn btn-primary flex-grow-1" type="submit">Filter</button>
            <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/approvals">Clear</a>
        </div>
    </form>

    <div class="d-flex justify-content-between align-items-center mb-2">
        <span class="form-hint"><c:out value="${approvalPage.totalRecords}"/> matching approval items</span>
        <span class="form-hint">Page <c:out value="${approvalPage.currentPage}"/> of <c:out value="${approvalPage.totalPages}"/></span>
    </div>

    <div class="table-responsive">
        <table class="table table-hover align-middle mb-0">
            <thead>
            <tr>
                <th>Reference</th>
                <th>Subject</th>
                <th>Requester</th>
                <th>Type / Category</th>
                <th>Class / Priority</th>
                <th>Submitted</th>
                <th>Status</th>
                <th>Physical gate</th>
                <th>Stage</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="item" items="${approvalPage.items}">
                <c:url var="ticketUrl" value="/tickets/view">
                    <c:param name="id" value="${item.ticketId}"/>
                </c:url>
                <tr>
                    <td><a class="ticket-link" href="${ticketUrl}"><c:out value="${item.ticketNumber}"/></a></td>
                    <td><c:out value="${item.subject}"/></td>
                    <td><c:out value="${item.requesterName}"/></td>
                    <td>
                        <div><c:out value="${item.requestType}"/></div>
                        <div class="small text-secondary"><c:out value="${item.categoryName}"/></div>
                    </td>
                    <td>
                        <span class="badge text-bg-light border"><c:out value="${item.priority}"/></span>
                        <span class="small text-secondary ms-1"><c:out value="${item.classification}"/></span>
                    </td>
                    <td class="small"><c:out value="${item.submittedAt}"/></td>
                    <td><c:out value="${item.currentStatus}"/></td>
                    <td>
                        <c:choose>
                            <c:when test="${item.physicalDocumentRequired}">
                                <span class="badge text-bg-warning"><c:out value="${item.physicalGateStatus}"/></span>
                            </c:when>
                            <c:otherwise>Not required</c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <div><c:out value="${item.stageCode}"/></div>
                        <div class="small text-secondary"><c:out value="${item.stageStatus}"/> (cycle <c:out value="${item.cycleNumber}"/>)</div>
                    </td>
                </tr>
            </c:forEach>
            <c:if test="${empty approvalPage.items}">
                <tr><td colspan="9" class="text-center text-secondary py-4">No matching approval items found.</td></tr>
            </c:if>
            </tbody>
        </table>
    </div>

    <c:if test="${approvalPage.totalPages gt 1}">
        <nav class="d-flex justify-content-between mt-3" aria-label="Approval queue pages">
            <c:url var="previousUrl" value="/approvals">
                <c:param name="page" value="${approvalPage.previousPage}"/>
                <c:param name="q" value="${filter.ticketNumber}"/>
                <c:param name="requester" value="${filter.requester}"/>
                <c:param name="priority" value="${filter.priority}"/>
                <c:param name="status" value="${filter.status}"/>
                <c:param name="requestTypeId" value="${filter.requestTypeId > 0 ? filter.requestTypeId : ''}"/>
                <c:param name="submittedDate" value="${filter.submittedDate}"/>
            </c:url>
            <c:url var="nextUrl" value="/approvals">
                <c:param name="page" value="${approvalPage.nextPage}"/>
                <c:param name="q" value="${filter.ticketNumber}"/>
                <c:param name="requester" value="${filter.requester}"/>
                <c:param name="priority" value="${filter.priority}"/>
                <c:param name="status" value="${filter.status}"/>
                <c:param name="requestTypeId" value="${filter.requestTypeId > 0 ? filter.requestTypeId : ''}"/>
                <c:param name="submittedDate" value="${filter.submittedDate}"/>
            </c:url>
            <a class="btn btn-outline-secondary btn-sm ${not approvalPage.hasPrevious ? 'disabled' : ''}" href="${previousUrl}" aria-disabled="${not approvalPage.hasPrevious}">Previous</a>
            <a class="btn btn-outline-secondary btn-sm ${not approvalPage.hasNext ? 'disabled' : ''}" href="${nextUrl}" aria-disabled="${not approvalPage.hasNext}">Next</a>
        </nav>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
