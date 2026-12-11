<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="SLA management"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading">
    <p class="eyebrow mb-2">Administration</p>
    <h1 class="mb-2">SLA management</h1>
</section>
<section class="content-card mb-4"><h2 class="h5">Priority interruption policy</h2>
    <p class="form-hint">A lower numeric priority rank is more urgent. An interruption is allowed only when the paused ticket's rank exceeds the urgent ticket's rank by at least the configured gap.</p>
    <form method="post" action="${pageContext.request.contextPath}/admin/sla" class="row g-3 align-items-end">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>"/><input type="hidden" name="action" value="UPDATE_INTERRUPTION_POLICY"/>
        <div class="col-md-4"><label class="form-label" for="minimumRankGap">Minimum priority rank gap</label><select class="form-select" id="minimumRankGap" name="minimumRankGap"><option value="1" ${priorityInterruptionPolicy.minimumRankGap eq 1 ? 'selected' : ''}>1 · any higher priority</option><option value="2" ${priorityInterruptionPolicy.minimumRankGap eq 2 ? 'selected' : ''}>2</option><option value="3" ${priorityInterruptionPolicy.minimumRankGap eq 3 ? 'selected' : ''}>3</option></select></div>
        <div class="col-md-4 form-check ms-3"><input class="form-check-input" id="enabled" type="checkbox" name="enabled" value="true" ${priorityInterruptionPolicy.enabled ? 'checked' : ''}/><label class="form-check-label" for="enabled">Allow HoD priority interruptions</label></div>
        <div class="col-12"><button class="btn btn-outline-primary" type="submit">Save interruption policy</button></div>
    </form>
</section>
<section class="content-card mb-4"><h2 class="h5">SLA notification and escalation policy</h2>
    <p class="form-hint">Thresholds use the current effective deadline. A breach sends escalation to the ticket HoD; P1 breaches can also notify active organization administrators. SLA snapshots and deadlines are unchanged.</p>
    <form method="post" action="${pageContext.request.contextPath}/admin/sla" class="row g-3 align-items-end">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>"/><input type="hidden" name="action" value="UPDATE_ESCALATION_POLICY"/>
        <div class="col-md-3"><label class="form-label">Warning threshold (%)<input class="form-control" type="number" min="1" max="98" name="warningPercent" value="${slaEscalationPolicy.warningPercent}" required/></label></div>
        <div class="col-md-3"><label class="form-label">Critical threshold (%)<input class="form-control" type="number" min="2" max="99" name="criticalPercent" value="${slaEscalationPolicy.criticalPercent}" required/></label></div>
        <div class="col-md-4 form-check"><input class="form-check-input" type="checkbox" id="notifyAdmins" name="notifyAdmins" value="true" ${slaEscalationPolicy.notifyAdminsForCritical?'checked':''}/><label class="form-check-label" for="notifyAdmins">Notify admins on overdue P1 tickets</label></div>
        <div class="col-12"><button class="btn btn-outline-primary">Save escalation policy</button></div>
    </form>
</section>
<section class="content-card mb-4">
    <h2 class="h5">Priority performance</h2>
    <div class="table-responsive">
        <table class="table table-hover align-middle mb-0">
            <thead><tr><th>Priority</th><th>Tickets</th><th>Resolved</th><th>Breaches</th><th>Compliance</th></tr></thead>
            <tbody>
            <c:forEach var="priority" items="${slaPriorityPerformance}">
                <tr>
                    <td><c:out value="${priority.priorityCode}"/></td>
                    <td><c:out value="${priority.ticketCount}"/></td>
                    <td><c:out value="${priority.resolvedCount}"/></td>
                    <td><c:out value="${priority.breachCount}"/></td>
                    <td><c:out value="${priority.compliancePercent}"/>%</td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
</section>
<section class="content-card mb-4">
    <h2 class="h5">Monthly SLA trends</h2>
    <div class="table-responsive">
        <table class="table table-hover align-middle mb-0">
            <thead><tr><th>Month</th><th>Tickets</th><th>Resolved</th><th>Breaches</th><th>Compliance</th></tr></thead>
            <tbody>
            <c:forEach var="month" items="${slaMonthlyTrends}">
                <tr>
                    <td><c:out value="${month.month}"/></td>
                    <td><c:out value="${month.ticketCount}"/></td>
                    <td><c:out value="${month.resolvedCount}"/></td>
                    <td><c:out value="${month.breachCount}"/></td>
                    <td><c:out value="${month.compliancePercent}"/>%</td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
</section>
<section class="content-card mb-4">
    <h2 class="h5">Organisation performance</h2>
    <div class="table-responsive">
        <table class="table table-hover align-middle mb-0">
            <thead><tr><th>Department</th><th>Resolved</th><th>Breaches</th><th>Approaching</th><th>Avg resolution</th><th>Compliance</th></tr></thead>
            <tbody>
            <c:forEach var="dept" items="${slaPerformance}">
                <tr>
                    <td><c:out value="${dept.departmentName}"/></td>
                    <td><c:out value="${dept.resolvedCount}"/></td>
                    <td><c:out value="${dept.breachCount}"/></td>
                    <td><c:out value="${dept.approachingCount}"/></td>
                    <td><c:out value="${dept.averageResolutionSeconds}"/> seconds</td>
                    <td><c:out value="${dept.compliancePercent}"/>%</td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
</section>
<section class="content-card mb-4">
    <h2 class="h5">Active SLA policy targets</h2>
    <div class="table-responsive">
        <table class="table table-hover align-middle mb-0">
            <thead><tr><th>Policy</th><th>Request type</th><th>Priority</th><th>Target</th><th>Version</th></tr></thead>
            <tbody>
            <c:forEach var="policy" items="${slaPolicies}">
                <tr>
                    <td><c:out value="${policy.policyCode}"/></td>
                    <td><c:out value="${policy.requestTypeName}"/></td>
                    <td><c:out value="${policy.priorityCode}"/></td>
                    <td><c:out value="${policy.targetSeconds}"/> seconds</td>
                    <td><c:out value="${policy.versionNumber}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
</section>
<section class="content-card">
    <h2 class="h5">Create policy version</h2>
    <p class="form-hint">Creating a version closes the previous active version and does not rewrite existing ticket snapshots.</p>
    <form method="post" action="${pageContext.request.contextPath}/admin/sla" class="row g-3">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
        <div class="col-md-4">
            <label class="form-label" for="policyCode">Policy code</label>
            <input class="form-control" id="policyCode" name="policyCode" maxlength="48" required>
        </div>
        <div class="col-md-4">
            <label class="form-label" for="requestTypeId">Request type ID</label>
            <input class="form-control" id="requestTypeId" name="requestTypeId" type="number" min="1" required>
        </div>
        <div class="col-md-2">
            <label class="form-label" for="priorityCode">Priority</label>
            <select class="form-select" id="priorityCode" name="priorityCode" required>
                <option value="P1">P1</option><option value="P2">P2</option>
                <option value="P3">P3</option><option value="P4">P4</option>
            </select>
        </div>
        <div class="col-md-2">
            <label class="form-label" for="targetSeconds">Target seconds</label>
            <input class="form-control" id="targetSeconds" name="targetSeconds" type="number" min="1" required>
        </div>
        <div class="col-12">
            <label class="form-label" for="description">Description</label>
            <textarea class="form-control" id="description" name="description" maxlength="500"></textarea>
        </div>
        <div class="col-12"><button class="btn btn-primary" type="submit">Create policy version</button></div>
    </form>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
