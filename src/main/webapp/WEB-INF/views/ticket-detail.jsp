<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Ticket detail"/>
<c:set var="summary" value="${ticket.summary}"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<div class="d-flex align-items-center justify-content-between flex-wrap gap-2 mb-4">
    <a class="text-link" href="${pageContext.request.contextPath}/tickets">&larr; Back to tickets</a>
    <c:if test="${isHod}">
        <a class="text-link" href="${pageContext.request.contextPath}/approvals">Back to approval queue</a>
    </c:if>
    <span class="badge text-bg-light border"><c:out value="${summary.status}"/></span>
</div>

<c:if test="${not empty workflowSuccess}">
    <div class="alert alert-success" role="status"><c:out value="${workflowSuccess}"/></div>
</c:if>
<c:if test="${not empty workflowError}">
    <div class="alert alert-danger" role="alert"><c:out value="${workflowError}"/></div>
</c:if>

<section class="page-heading">
    <p class="eyebrow mb-2"><c:out value="${summary.ticketNumber}"/> &middot; <c:out value="${summary.requestType}"/></p>
    <h1 class="mb-2"><c:out value="${summary.subject}"/></h1>
    <p><c:out value="${summary.classification}"/> &middot; Priority <c:out value="${summary.priority}"/></p>
</section>

<div class="row g-4">
    <div class="col-12 col-lg-8">
        <section class="content-card mb-4">
            <h2 class="h5">Request details</h2>
            <dl class="row mb-0">
                <dt class="col-sm-4">Requester</dt><dd class="col-sm-8"><c:out value="${ticket.requesterName}"/> (<c:out value="${ticket.requesterEmail}"/>)</dd>
                <dt class="col-sm-4">Requesting department</dt><dd class="col-sm-8"><c:out value="${summary.requestingDepartment}"/></dd>
                <dt class="col-sm-4">Receiving department</dt><dd class="col-sm-8"><c:out value="${summary.receivingDepartment}"/></dd>
                <c:if test="${not empty workflow}">
                    <dt class="col-sm-4">Category</dt><dd class="col-sm-8"><c:out value="${workflow.categoryName}"/></dd>
                    <dt class="col-sm-4">Submitted</dt><dd class="col-sm-8"><c:out value="${workflow.submittedAt}"/></dd>
                    <dt class="col-sm-4">Revision / Approval cycle</dt>
                    <dd class="col-sm-8">
                        Revision <c:out value="${workflow.currentRevisionNumber}"/>
                        <c:if test="${not empty workflow.currentCycleNumber}">
                            &middot; Cycle <c:out value="${workflow.currentCycleNumber}"/> (<c:out value="${workflow.currentCycleStatus}"/>)
                        </c:if>
                    </dd>
                </c:if>
                <dt class="col-sm-4">Last updated</dt><dd class="col-sm-8"><c:out value="${summary.updatedAt}"/></dd>
            </dl>
            <hr>
            <h3 class="h6">Description</h3>
            <p class="text-break"><c:out value="${ticket.description}"/></p>
            <c:if test="${not empty ticket.justification}">
                <h3 class="h6">Justification</h3><p class="text-break"><c:out value="${ticket.justification}"/></p>
            </c:if>
            <c:if test="${not empty ticket.impactSummary}">
                <h3 class="h6">Impact summary</h3><p class="text-break mb-0"><c:out value="${ticket.impactSummary}"/></p>
            </c:if>
        </section>

        <section class="content-card mb-4">
            <h2 class="h5 mb-3">Attachments</h2>
            <c:choose>
                <c:when test="${empty attachments}">
                    <p class="text-secondary mb-0">No attachments are recorded for this ticket.</p>
                </c:when>
                <c:otherwise>
                    <ul class="list-group list-group-flush">
                        <c:forEach var="att" items="${attachments}">
                            <li class="list-group-item px-0 d-flex justify-content-between align-items-center flex-wrap gap-2">
                                <div>
                                    <strong><c:out value="${att.originalFilename}"/></strong>
                                    <div class="small text-secondary"><c:out value="${att.mediaType}"/> &middot; <c:out value="${att.fileSizeBytes}"/> bytes</div>
                                </div>
                                <div class="small text-secondary"><c:out value="${att.uploadedByName}"/> &middot; <c:out value="${att.uploadedAt}"/></div>
                            </li>
                        </c:forEach>
                    </ul>
                </c:otherwise>
            </c:choose>
        </section>

        <section class="content-card mb-4">
            <h2 class="h5 mb-3">Approval &amp; rejection history</h2>
            <c:choose>
                <c:when test="${empty approvalDecisions}">
                    <p class="text-secondary mb-0">No approval decisions have been recorded yet.</p>
                </c:when>
                <c:otherwise>
                    <div class="table-responsive">
                        <table class="table table-sm align-middle mb-0">
                            <thead>
                            <tr><th>Cycle</th><th>Stage</th><th>Department</th><th>Decision</th><th>Actor</th><th>Remarks</th><th>Decided</th></tr>
                            </thead>
                            <tbody>
                            <c:forEach var="dec" items="${approvalDecisions}">
                                <tr>
                                    <td><c:out value="${dec.cycleNumber}"/></td>
                                    <td><c:out value="${dec.stageCode}"/></td>
                                    <td><c:out value="${dec.departmentName}"/></td>
                                    <td>
                                        <span class="badge ${dec.decision eq 'APPROVED' ? 'text-bg-success' : 'text-bg-danger'}">
                                            <c:out value="${dec.decision}"/>
                                        </span>
                                    </td>
                                    <td><c:out value="${dec.approverName}"/></td>
                                    <td class="text-break"><c:out value="${dec.decisionRemark}"/></td>
                                    <td class="small"><c:out value="${dec.decidedAt}"/></td>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>

        <section class="content-card">
            <h2 class="h5 mb-4">Ticket history</h2>
            <c:choose>
                <c:when test="${empty history}"><p class="text-secondary mb-0">No history events are available.</p></c:when>
                <c:otherwise>
                    <c:forEach var="event" items="${history}">
                        <div class="history-item">
                            <strong><c:out value="${event.eventCode}"/></strong>
                            <div class="history-meta">
                                <c:out value="${event.actorName}"/> &middot; <c:out value="${event.happenedAt}"/>
                            </div>
                            <c:if test="${not empty event.previousStatus or not empty event.newStatus}">
                                <div class="small mt-1">
                                    <c:out value="${event.previousStatus}"/> &rarr; <c:out value="${event.newStatus}"/>
                                </div>
                            </c:if>
                            <c:if test="${not empty event.reason}">
                                <div class="small text-break mt-1"><c:out value="${event.reason}"/></div>
                            </c:if>
                        </div>
                    </c:forEach>
                </c:otherwise>
            </c:choose>
        </section>
    </div>

    <aside class="col-12 col-lg-4">
        <c:if test="${not empty technicianDetails}">
            <section class="content-card mb-4">
                <h2 class="h6">Assignment history</h2>
                <c:forEach var="assignment" items="${technicianDetails.assignmentHistory}">
                    <div class="history-item">
                        <strong><c:out value="${assignment.assigneeName}"/></strong>
                        <div class="history-meta">
                            Assigned by <c:out value="${assignment.assignedByName}"/> &middot;
                            <c:out value="${assignment.assignedAt}"/>
                        </div>
                        <c:if test="${not empty assignment.reason}">
                            <div class="small mt-1"><c:out value="${assignment.reason}"/></div>
                        </c:if>
                        <c:if test="${not empty assignment.acceptedAt}">
                            <div class="small mt-1">Accepted: <c:out value="${assignment.acceptedAt}"/></div>
                        </c:if>
                        <c:if test="${not empty assignment.workStartedAt}">
                            <div class="small mt-1">Work started: <c:out value="${assignment.workStartedAt}"/></div>
                        </c:if>
                        <c:if test="${not empty assignment.endedAt}">
                            <div class="small text-secondary mt-1">Assignment ended: <c:out value="${assignment.endedAt}"/></div>
                        </c:if>
                    </div>
                </c:forEach>
            </section>
        </c:if>

        <c:if test="${not empty technicianDetails and technicianDetails.currentAssignmentForUser and summary.status eq 'ASSIGNED' and not technicianDetails.accepted}">
            <section class="content-card mb-4">
                <h2 class="h6">Accept assignment</h2>
                <p class="small text-secondary">Accepting records your acknowledgement; it does not start the SLA clock or change the ticket's SLA deadline.</p>
                <form method="post" action="${pageContext.request.contextPath}/technician/action" data-confirm="Accept this ticket assignment?">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="assignmentId" value="<c:out value='${technicianDetails.currentAssignmentId}'/>">
                    <input type="hidden" name="action" value="ACCEPT">
                    <button class="btn btn-primary w-100" type="submit">Accept assignment</button>
                </form>
            </section>
        </c:if>

        <c:if test="${not empty technicianDetails and technicianDetails.currentAssignmentForUser and summary.status eq 'ASSIGNED' and technicianDetails.accepted}">
            <section class="content-card mb-4">
                <h2 class="h6">Start work</h2>
                <p class="small text-secondary">Accepted at <c:out value="${technicianDetails.acceptedAt}"/>.</p>
                <form method="post" action="${pageContext.request.contextPath}/technician/action" data-confirm="Start work on this assigned ticket?">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="assignmentId" value="<c:out value='${technicianDetails.currentAssignmentId}'/>">
                    <input type="hidden" name="action" value="START">
                    <button class="btn btn-success w-100" type="submit">Start work</button>
                </form>
            </section>
        </c:if>

        <c:if test="${not empty technicianDetails and technicianDetails.currentAssignmentForUser and summary.status eq 'IN_PROGRESS'}">
            <section class="content-card mb-4">
                <h2 class="h6">Record work update</h2>
                <form method="post" action="${pageContext.request.contextPath}/technician/action">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="assignmentId" value="<c:out value='${technicianDetails.currentAssignmentId}'/>">
                    <input type="hidden" name="action" value="WORK_LOG">
                    <div class="mb-2">
                        <label class="form-label" for="workPerformed">Work performed</label>
                        <textarea class="form-control" id="workPerformed" name="workPerformed" rows="2" maxlength="1000" required></textarea>
                    </div>
                    <div class="mb-2">
                        <label class="form-label" for="findings">Investigation findings <span class="text-secondary fw-normal">(optional)</span></label>
                        <textarea class="form-control" id="findings" name="findings" rows="2" maxlength="1000"></textarea>
                    </div>
                    <div class="mb-2">
                        <label class="form-label" for="actionsTaken">Actions taken <span class="text-secondary fw-normal">(optional)</span></label>
                        <textarea class="form-control" id="actionsTaken" name="actionsTaken" rows="2" maxlength="1000"></textarea>
                    </div>
                    <div class="mb-2">
                        <label class="form-label" for="progressUpdate">Progress update <span class="text-secondary fw-normal">(optional)</span></label>
                        <textarea class="form-control" id="progressUpdate" name="progressUpdate" rows="2" maxlength="1000"></textarea>
                    </div>
                    <div class="mb-3">
                        <label class="form-label" for="durationMinutes">Time spent in minutes <span class="text-secondary fw-normal">(optional)</span></label>
                        <input class="form-control" id="durationMinutes" name="durationMinutes" type="number" min="1" max="1440">
                    </div>
                    <button class="btn btn-primary w-100" type="submit">Save work update</button>
                </form>
            </section>

            <section class="content-card mb-4">
                <h2 class="h6">Place ticket on hold</h2>
                <form method="post" action="${pageContext.request.contextPath}/technician/action" data-confirm="Place this ticket on hold? The requester and department HoD will be notified.">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="assignmentId" value="<c:out value='${technicianDetails.currentAssignmentId}'/>">
                    <input type="hidden" name="action" value="HOLD">
                    <label class="form-label" for="holdReason">Reason (required)</label>
                    <textarea class="form-control mb-3" id="holdReason" name="reason" rows="3" maxlength="2000" required></textarea>
                    <button class="btn btn-warning w-100" type="submit">Place on hold</button>
                </form>
            </section>

            <section class="content-card mb-4">
                <h2 class="h6">Submit resolution</h2>
                <form method="post" action="${pageContext.request.contextPath}/technician/action" data-confirm="Submit this resolution for verification? You will not be able to close the ticket.">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="assignmentId" value="<c:out value='${technicianDetails.currentAssignmentId}'/>">
                    <input type="hidden" name="action" value="RESOLVE">
                    <label class="form-label" for="resolutionSummary">Resolution summary</label>
                    <textarea class="form-control mb-3" id="resolutionSummary" name="resolutionSummary" rows="2" maxlength="2000" required></textarea>
                    <label class="form-label" for="resolutionNotes">Detailed resolution notes</label>
                    <textarea class="form-control mb-3" id="resolutionNotes" name="resolutionNotes" rows="4" required></textarea>
                    <p class="small text-secondary">Resolution notes are retained with the ticket. File uploads are not currently available in this application.</p>
                    <button class="btn btn-success w-100" type="submit">Submit resolution</button>
                </form>
            </section>
        </c:if>

        <c:if test="${not empty technicianDetails and technicianDetails.currentAssignmentForUser and summary.status eq 'ON_HOLD' and not activePriorityInterruption}">
            <section class="content-card mb-4">
                <h2 class="h6">Resume work</h2>
                <form method="post" action="${pageContext.request.contextPath}/technician/action" data-confirm="Resume work on this ticket? The requester and department HoD will be notified.">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="assignmentId" value="<c:out value='${technicianDetails.currentAssignmentId}'/>">
                    <input type="hidden" name="action" value="RESUME">
                    <label class="form-label" for="resumeRemark">Resumption remark (required)</label>
                    <textarea class="form-control mb-3" id="resumeRemark" name="remark" rows="3" maxlength="2000" required></textarea>
                    <button class="btn btn-primary w-100" type="submit">Resume work</button>
                </form>
            </section>
        </c:if>

        <c:if test="${not empty technicianDetails}">
            <section class="content-card mb-4">
                <h2 class="h6">Work logs</h2>
                <c:choose>
                    <c:when test="${empty technicianDetails.workLogs}">
                        <p class="small text-secondary mb-0">No work updates have been recorded.</p>
                    </c:when>
                    <c:otherwise>
                        <c:forEach var="log" items="${technicianDetails.workLogs}">
                            <div class="history-item">
                                <strong><c:out value="${log.contributorName}"/></strong>
                                <div class="history-meta">Recorded <c:out value="${log.recordedAt}"/></div>
                                <p class="small text-break mt-2 mb-0"><c:out value="${log.workSummary}"/></p>
                                <c:if test="${not empty log.endedAt}">
                                    <div class="small text-secondary mt-1">Work interval: <c:out value="${log.startedAt}"/> – <c:out value="${log.endedAt}"/></div>
                                </c:if>
                            </div>
                        </c:forEach>
                    </c:otherwise>
                </c:choose>
            </section>

            <section class="content-card mb-4">
                <h2 class="h6">Hold and resume history</h2>
                <c:choose>
                    <c:when test="${empty technicianDetails.holdIntervals}">
                        <p class="small text-secondary mb-0">No hold intervals are recorded.</p>
                    </c:when>
                    <c:otherwise>
                        <c:forEach var="hold" items="${technicianDetails.holdIntervals}">
                            <div class="history-item">
                                <strong>On hold</strong>
                                <div class="history-meta">From <c:out value="${hold.startedAt}"/>
                                    <c:if test="${not empty hold.endedAt}"> to <c:out value="${hold.endedAt}"/></c:if>
                                </div>
                                <p class="small text-break mt-1 mb-0"><c:out value="${hold.reason}"/></p>
                            </div>
                        </c:forEach>
                    </c:otherwise>
                </c:choose>
                <p class="small text-secondary mt-2 mb-0">Resumption remarks are in the ticket status history.</p>
            </section>
        </c:if>

        <c:if test="${not empty technicianDetails.resolutions}">
            <section class="content-card mb-4">
                <h2 class="h6">Resolution history</h2>
                <c:forEach var="resolution" items="${technicianDetails.resolutions}">
                    <div class="history-item">
                        <strong><c:out value="${resolution.verificationStatus}"/></strong>
                        <div class="history-meta"><c:out value="${resolution.technicianName}"/> &middot; <c:out value="${resolution.resolvedAt}"/></div>
                        <p class="small text-break mt-2 mb-0"><c:out value="${resolution.summary}"/></p>
                        <c:if test="${not empty resolution.verifiedByName}">
                            <div class="small text-secondary mt-2">
                                Verified by <c:out value="${resolution.verifiedByName}"/>
                                <c:if test="${not empty resolution.verifiedAt}"> at <c:out value="${resolution.verifiedAt}"/></c:if>
                            </div>
                        </c:if>
                        <c:if test="${not empty resolution.verificationRemarks}">
                            <p class="small text-break mt-1 mb-0">Verification remarks: <c:out value="${resolution.verificationRemarks}"/></p>
                        </c:if>
                    </div>
                </c:forEach>
            </section>
        </c:if>

        <c:if test="${canVerifyRequester}">
            <section class="content-card mb-4">
                <h2 class="h6">Requester verification</h2>
                <p class="small text-secondary">Review the resolution details above. Accept the resolution or return it with an explanation.</p>
                <form method="post" action="${pageContext.request.contextPath}/tickets/verification" class="mb-3">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="action" value="ACCEPT">
                    <button class="btn btn-success w-100" type="submit">Accept resolution and close ticket</button>
                </form>
                <form method="post" action="${pageContext.request.contextPath}/tickets/verification">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="action" value="REJECT">
                    <div class="mb-3">
                        <label class="form-label" for="verificationRejectionReason">Rejection reason</label>
                        <textarea class="form-control" id="verificationRejectionReason" name="reason"
                                  rows="3" maxlength="2000" required></textarea>
                    </div>
                    <button class="btn btn-danger w-100" type="submit">Reject resolution</button>
                </form>
            </section>
        </c:if>

        <c:if test="${canReopenTicket}">
            <section class="content-card mb-4">
                <h2 class="h6">Reopen ticket</h2>
                <p class="small text-secondary">Reopening preserves the original ticket, history, assignment, and SLA snapshot.</p>
                <form method="post" action="${pageContext.request.contextPath}/tickets/verification">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="action" value="REOPEN">
                    <div class="mb-3">
                        <label class="form-label" for="reopenReason">Reopening reason</label>
                        <textarea class="form-control" id="reopenReason" name="reason"
                                  rows="3" maxlength="2000" required></textarea>
                    </div>
                    <button class="btn btn-outline-primary w-100" type="submit">Reopen ticket</button>
                </form>
            </section>
        </c:if>

        <c:if test="${not empty workflow}">
            <section class="content-card mb-4">
                <h2 class="h6">SLA target &amp; deadline</h2>
                <c:choose>
                    <c:when test="${not empty workflow.slaTargetSeconds}">
                        <dl class="row mb-0 small">
                            <dt class="col-5">Target (sec)</dt><dd class="col-7"><c:out value="${workflow.slaTargetSeconds}"/></dd>
                            <dt class="col-5">Base deadline</dt><dd class="col-7"><c:out value="${workflow.slaBaseDeadline}"/></dd>
                            <dt class="col-5">Effective deadline</dt><dd class="col-7 mb-0"><c:out value="${workflow.slaEffectiveDeadline}"/></dd>
                        </dl>
                    </c:when>
                    <c:otherwise><p class="text-secondary small mb-0">No SLA snapshot recorded.</p></c:otherwise>
                </c:choose>
            </section>
        </c:if>

        <section class="content-card mb-4">
            <h2 class="h6">SLA status</h2>
            <c:choose>
                <c:when test="${not empty slaStatus and not empty slaStatus.originalDeadline}">
                    <dl class="row mb-0 small">
                        <dt class="col-5">State</dt><dd class="col-7"><span class="badge ${slaStatus.state eq 'BREACHED' ? 'text-bg-danger' : (slaStatus.state eq 'CRITICAL' ? 'text-bg-warning' : 'text-bg-success')}"><c:out value="${slaStatus.state}"/></span></dd>
                        <dt class="col-5">Consumed</dt><dd class="col-7"><c:out value="${slaStatus.consumedPercent}"/>%</dd>
                        <dt class="col-5">Original deadline</dt><dd class="col-7"><c:out value="${slaStatus.originalDeadline}"/></dd>
                        <dt class="col-5">Effective deadline</dt><dd class="col-7"><c:out value="${slaStatus.effectiveDeadline}"/></dd>
                        <dt class="col-5">Remaining</dt><dd class="col-7"><c:out value="${slaStatus.remainingSeconds}"/> seconds</dd>
                        <dt class="col-5">Overdue</dt><dd class="col-7 mb-0"><c:out value="${slaStatus.overdueSeconds}"/> seconds</dd>
                    </dl>
                    <c:if test="${isOrganizationAdmin or isReceivingHodForTicket}">
                        <form method="post" action="${pageContext.request.contextPath}/tickets/sla-adjust" class="mt-3">
                            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                            <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                            <label class="form-label" for="slaAdjustmentSeconds">Authorised deadline adjustment (seconds)</label>
                            <input class="form-control mb-2" id="slaAdjustmentSeconds" name="adjustmentSeconds" type="number" min="1" required>
                            <label class="form-label" for="slaAdjustmentReason">Reason</label>
                            <textarea class="form-control mb-2" id="slaAdjustmentReason" name="reason" maxlength="2000" rows="2" required></textarea>
                            <button class="btn btn-outline-primary w-100" type="submit">Apply SLA adjustment</button>
                        </form>
                    </c:if>
                </c:when>
                <c:otherwise><p class="text-secondary small mb-0">No immutable SLA snapshot recorded.</p></c:otherwise>
            </c:choose>
        </section>

        <section class="content-card mb-4">
            <h2 class="h6">Physical documentation</h2>
            <c:choose>
                <c:when test="${summary.physicalDocumentRequired}">
                    <p class="mb-1">Required (<c:out value="${workflow.recordedPhysicalSignatures}"/> / <c:out value="${workflow.requiredHodSignatures}"/> signatures)</p>
                    <span class="badge ${summary.physicalGateStatus eq 'SATISFIED' ? 'text-bg-success' : 'text-bg-warning'}">
                        <c:out value="${summary.physicalGateStatus}"/>
                    </span>
                </c:when>
                <c:otherwise><p class="mb-0 text-secondary">Not required for this request.</p></c:otherwise>
            </c:choose>
        </section>

        <c:if test="${canApprovePendingStage}">
            <section class="content-card mb-4">
                <h2 class="h6">HoD approval decision</h2>
                <p class="form-hint">
                    Stage: <strong><c:out value="${workflow.pendingStageCode}"/></strong>
                    (<c:out value="${workflow.pendingStageDepartmentName}"/>, cycle <c:out value="${workflow.currentCycleNumber}"/>)
                </p>
                <form method="post" action="${pageContext.request.contextPath}/tickets/decision">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="stageId" value="<c:out value='${workflow.pendingStageId}'/>">
                    <input type="hidden" name="cycleNumber" value="<c:out value='${workflow.currentCycleNumber}'/>">
                    <input type="hidden" name="decision" value="APPROVED">
                    <div class="mb-3">
                        <label class="form-label" for="approvalRemarks">Approval remarks <span class="text-secondary fw-normal">(optional)</span></label>
                        <textarea class="form-control" id="approvalRemarks" name="remarks" rows="3" maxlength="2000"></textarea>
                    </div>
                    <button class="btn btn-success w-100" type="submit">Approve</button>
                </form>
                <hr>
                <form method="post" action="${pageContext.request.contextPath}/tickets/decision">
                    <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                    <input type="hidden" name="stageId" value="<c:out value='${workflow.pendingStageId}'/>">
                    <input type="hidden" name="cycleNumber" value="<c:out value='${workflow.currentCycleNumber}'/>">
                    <input type="hidden" name="decision" value="REJECTED">
                    <div class="mb-3">
                        <label class="form-label" for="rejectionReason">Rejection reason</label>
                        <textarea class="form-control" id="rejectionReason" name="remarks" rows="3"
                                  maxlength="2000" required></textarea>
                    </div>
                    <button class="btn btn-danger w-100" type="submit">Reject</button>
                </form>
            </section>
        </c:if>

        <c:if test="${not empty workflow.currentAssigneeName}">
            <section class="content-card mb-4">
                <h2 class="h6">Current assignment</h2>
                <dl class="row mb-0 small">
                    <dt class="col-5">Assignee</dt><dd class="col-7"><c:out value="${workflow.currentAssigneeName}"/></dd>
                    <dt class="col-5">Assigned by</dt><dd class="col-7"><c:out value="${workflow.assignedByName}"/></dd>
                    <dt class="col-5">Assigned at</dt><dd class="col-7"><c:out value="${workflow.assignedAt}"/></dd>
                    <c:if test="${not empty workflow.assignmentReason}">
                        <dt class="col-5">Remarks</dt><dd class="col-7 mb-0"><c:out value="${workflow.assignmentReason}"/></dd>
                    </c:if>
                </dl>
            </section>
        </c:if>

        <c:if test="${isReceivingHodForTicket and (summary.status eq 'APPROVED' or summary.status eq 'REOPENED')}">
            <section class="content-card">
                <h2 class="h6">Assign ticket</h2>
                <c:choose>
                    <c:when test="${not physicalGateSatisfied}">
                        <div class="alert alert-warning small mb-0" role="alert">
                            Assignment is blocked because the physical documentation gate is still <strong>PENDING</strong>.
                        </div>
                    </c:when>
                    <c:when test="${empty eligibleAssignees}">
                        <p class="text-secondary small mb-0">No active eligible technicians or employees were found in this department.</p>
                    </c:when>
                    <c:otherwise>
                        <form method="post" action="${pageContext.request.contextPath}/tickets/assign">
                            <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                            <input type="hidden" name="ticketId" value="<c:out value='${summary.ticketId}'/>">
                            <div class="mb-3">
                                <label class="form-label" for="assigneeUserId">Eligible department member</label>
                                <select class="form-select" id="assigneeUserId" name="assigneeUserId" required>
                                    <option value="">Choose assignee</option>
                                    <c:forEach var="person" items="${eligibleAssignees}">
                                        <option value="<c:out value='${person.userId}'/>">
                                            <c:out value="${person.fullName}"/> (<c:out value="${person.roleCode}"/> &middot; ongoing: <c:out value="${person.ongoingCount}"/>, completed: <c:out value="${person.completedCount}"/>)
                                        </option>
                                    </c:forEach>
                                </select>
                            </div>
                            <div class="mb-3">
                                <label class="form-label" for="reason">Assignment remarks <span class="text-secondary fw-normal">(optional)</span></label>
                                <textarea class="form-control" id="reason" name="reason" rows="2" maxlength="1000"></textarea>
                            </div>
                            <button class="btn btn-primary w-100" type="submit">Assign ticket</button>
                        </form>
                    </c:otherwise>
                </c:choose>
            </section>
        </c:if>
    </aside>
</div>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
