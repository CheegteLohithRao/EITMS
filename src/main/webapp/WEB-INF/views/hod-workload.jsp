<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Technician workload"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading"><p class="eyebrow mb-2">Department operations</p><h1>Technician workload and priority interruptions</h1>
    <p>Workload reflects active assignments, P1/P2 tickets, interrupted tickets and completed assignments. No weighted score is used.</p></section>
<c:if test="${not empty workflowSuccess}"><div class="alert alert-success" role="status"><c:out value="${workflowSuccess}"/></div></c:if>
<c:if test="${not empty workflowError}"><div class="alert alert-danger" role="alert"><c:out value="${workflowError}"/></div></c:if>
<section class="content-card mb-4"><h2 class="h5">Technician workload</h2>
<div class="table-responsive"><table class="table table-hover align-middle mb-0"><thead><tr><th>Technician</th><th>Active</th><th>P1 critical</th><th>P2 high</th><th>Interrupted</th><th>Completed</th></tr></thead><tbody>
<c:forEach var="worker" items="${workloads}"><tr><td><c:out value="${worker.fullName}"/></td><td><c:out value="${worker.activeAssignments}"/></td><td><c:out value="${worker.criticalAssignments}"/></td><td><c:out value="${worker.highAssignments}"/></td><td><c:out value="${worker.interruptedAssignments}"/></td><td><c:out value="${worker.completedAssignments}"/></td></tr></c:forEach>
<c:if test="${empty workloads}"><tr><td colspan="6" class="text-secondary">No technician assignment history is available in your departments.</td></tr></c:if>
</tbody></table></div></section>
<section class="content-card mb-4"><h2 class="h5">Current active assignments</h2>
<div class="table-responsive"><table class="table table-hover align-middle mb-0"><thead><tr><th>Ticket</th><th>Technician</th><th>Priority</th><th>Status</th></tr></thead><tbody>
<c:forEach var="ticket" items="${activeWorkTickets}"><tr><td><a href="${pageContext.request.contextPath}/tickets/view?id=${ticket.ticketId}"><c:out value="${ticket.ticketNumber}"/></a></td><td><c:out value="${ticket.technicianName}"/></td><td><span class="badge ${ticket.priority eq 'P1' ? 'text-bg-danger' : ticket.priority eq 'P2' ? 'text-bg-warning' : 'text-bg-secondary'}"><c:out value="${ticket.priority}"/></span></td><td><c:out value="${ticket.status}"/></td></tr></c:forEach>
<c:if test="${empty activeWorkTickets}"><tr><td colspan="4" class="text-secondary">No active assignments in your departments.</td></tr></c:if>
</tbody></table></div></section>
<section class="content-card mb-4"><h2 class="h5">Authorize a priority interruption</h2>
<p class="form-hint">Choose an in-progress lower-priority assignment and a same-department approved ticket. The configured priority policy determines whether its priority is high enough. If the urgent ticket is unassigned, it will be assigned to this technician in the same transaction. Existing assignment to another person is rejected.</p>
<form method="post" action="${pageContext.request.contextPath}/hod/interruption" class="row g-3">
<input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>"/>
<div class="col-md-4"><label class="form-label" for="technicianId">Technician</label><select class="form-select" id="technicianId" name="technicianId" required><option value="">Choose technician</option><c:forEach var="worker" items="${workloads}"><option value="${worker.userId}"><c:out value="${worker.fullName}"/> · <c:out value="${worker.activeAssignments}"/> active</option></c:forEach></select></div>
<div class="col-md-4"><label class="form-label" for="pausedTicketId">Ticket to pause</label><select class="form-select" id="pausedTicketId" name="pausedTicketId" required><option value="">Choose in-progress assignment</option><c:forEach var="ticket" items="${activeWorkTickets}"><c:if test="${ticket.status eq 'IN_PROGRESS'}"><option value="${ticket.ticketId}"><c:out value="${ticket.ticketNumber}"/> · <c:out value="${ticket.priority}"/> · <c:out value="${ticket.technicianName}"/></option></c:if></c:forEach></select></div>
<div class="col-md-4"><label class="form-label" for="higherTicketId">Higher-priority ticket</label><select class="form-select" id="higherTicketId" name="higherTicketId" required><option value="">Choose approved P1/P2 ticket</option><c:forEach var="ticket" items="${priorityCandidates}"><option value="${ticket.ticketId}"><c:out value="${ticket.ticketNumber}"/> · <c:out value="${ticket.priority}"/> · <c:out value="${ticket.status}"/><c:if test="${ticket.technicianId gt 0}"> · assigned to <c:out value="${ticket.technicianName}"/></c:if></option></c:forEach></select></div>
<div class="col-12"><label class="form-label" for="reason">Mandatory reason</label><textarea class="form-control" id="reason" name="reason" maxlength="2000" required></textarea></div>
<div class="col-12"><button class="btn btn-primary" type="submit">Authorize interruption</button></div></form></section>
<section class="content-card mb-4"><h2 class="h5">Interruption history</h2><div class="table-responsive"><table class="table table-hover align-middle mb-0">
<thead><tr><th>Technician</th><th>Interrupted ticket</th><th>Priority ticket</th><th>Reason</th><th>Started</th><th>Resolved</th><th>Resumed</th><th>Status</th></tr></thead><tbody>
<c:forEach var="item" items="${interruptionHistory}"><tr><td><c:out value="${item.technicianName}"/></td><td><c:out value="${item.pausedTicketNumber}"/> · <c:out value="${item.pausedPriority}"/></td><td><c:out value="${item.higherTicketNumber}"/> · <c:out value="${item.higherPriority}"/></td><td><c:out value="${item.reason}"/></td><td><c:out value="${item.startedAt}"/></td><td><c:out value="${item.resolvedAt}"/></td><td><c:out value="${item.resumedAt}"/></td><td><c:out value="${item.status}"/></td></tr></c:forEach>
<c:if test="${empty interruptionHistory}"><tr><td colspan="8" class="text-secondary">No interruptions have been recorded.</td></tr></c:if></tbody></table></div></section>
<section class="content-card"><h2 class="h5">Work completion history</h2><div class="table-responsive"><table class="table table-hover align-middle mb-0">
<thead><tr><th>Ticket</th><th>Worker</th><th>Priority</th><th>Current outcome</th></tr></thead><tbody>
<c:forEach var="ticket" items="${completionHistory}"><tr><td><a href="${pageContext.request.contextPath}/tickets/view?id=${ticket.ticketId}"><c:out value="${ticket.ticketNumber}"/></a></td><td><c:out value="${ticket.technicianName}"/></td><td><c:out value="${ticket.priority}"/></td><td><c:out value="${ticket.status}"/></td></tr></c:forEach>
<c:if test="${empty completionHistory}"><tr><td colspan="4" class="text-secondary">No completed assignments have been recorded.</td></tr></c:if></tbody></table></div></section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
