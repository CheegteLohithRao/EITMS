<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="New ticket"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading">
    <p class="eyebrow mb-2">Request support</p>
    <h1 class="mb-2">Submit a ticket</h1>
    <p>Provide the details needed for the requesting and receiving departments to review your request.</p>
</section>
<section class="content-card">
    <form method="post" action="${pageContext.request.contextPath}/tickets/new">
        <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
        <div class="row g-3">
            <div class="col-12">
                <label class="form-label" for="subject">Subject</label>
                <input class="form-control" id="subject" name="subject" maxlength="200" required value="<c:out value='${param.subject}'/>">
                <c:if test="${not empty fieldErrors.subject}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.subject}"/></div></c:if>
            </div>
            <div class="col-12">
                <label class="form-label" for="description">Description</label>
                <textarea class="form-control" id="description" name="description" rows="6" maxlength="20000" required><c:out value="${param.description}"/></textarea>
                <c:if test="${not empty fieldErrors.description}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.description}"/></div></c:if>
            </div>
            <div class="col-12 col-lg-6">
                <label class="form-label" for="justification">Justification <span class="text-secondary fw-normal">(optional)</span></label>
                <textarea class="form-control" id="justification" name="justification" rows="3" maxlength="20000"><c:out value="${param.justification}"/></textarea>
                <c:if test="${not empty fieldErrors.justification}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.justification}"/></div></c:if>
            </div>
            <div class="col-12 col-lg-6">
                <label class="form-label" for="impactSummary">Impact summary <span class="text-secondary fw-normal">(optional)</span></label>
                <textarea class="form-control" id="impactSummary" name="impactSummary" rows="3" maxlength="20000"><c:out value="${param.impactSummary}"/></textarea>
                <c:if test="${not empty fieldErrors.impactSummary}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.impactSummary}"/></div></c:if>
            </div>
            <div class="col-12 col-md-6">
                <label class="form-label" for="requestTypeId">Request type</label>
                <select class="form-select" id="requestTypeId" name="requestTypeId" required>
                    <option value="">Choose a request type</option>
                    <c:forEach var="option" items="${requestTypes}">
                        <option value="<c:out value='${option.value}'/>" <c:if test="${param.requestTypeId eq option.value}">selected</c:if>><c:out value="${option.label}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty fieldErrors.requestTypeId}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.requestTypeId}"/></div></c:if>
            </div>
            <div class="col-12 col-md-6">
                <label class="form-label" for="categoryId">Category</label>
                <select class="form-select" id="categoryId" name="categoryId" required>
                    <option value="">Choose a category</option>
                    <c:forEach var="option" items="${categories}">
                        <option value="<c:out value='${option.value}'/>" <c:if test="${param.categoryId eq option.value}">selected</c:if>><c:out value="${option.label}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty fieldErrors.categoryId}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.categoryId}"/></div></c:if>
            </div>
            <div class="col-12 col-md-6">
                <label class="form-label" for="classificationCode">Classification</label>
                <select class="form-select" id="classificationCode" name="classificationCode" required>
                    <option value="">Choose a classification</option>
                    <c:forEach var="option" items="${classifications}">
                        <option value="<c:out value='${option.value}'/>" <c:if test="${param.classificationCode eq option.value}">selected</c:if>><c:out value="${option.label}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty fieldErrors.classificationCode}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.classificationCode}"/></div></c:if>
            </div>
            <div class="col-12 col-md-6">
                <label class="form-label" for="priorityCode">Priority</label>
                <select class="form-select" id="priorityCode" name="priorityCode" required>
                    <option value="">Choose a priority</option>
                    <c:forEach var="option" items="${priorities}">
                        <option value="<c:out value='${option.value}'/>" <c:if test="${param.priorityCode eq option.value}">selected</c:if>><c:out value="${option.label}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty fieldErrors.priorityCode}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.priorityCode}"/></div></c:if>
            </div>
            <div class="col-12 col-md-6">
                <label class="form-label" for="receivingDepartmentId">Receiving department</label>
                <select class="form-select" id="receivingDepartmentId" name="receivingDepartmentId" required>
                    <option value="">Choose one receiving department</option>
                    <c:forEach var="option" items="${departments}">
                        <option value="<c:out value='${option.value}'/>" <c:if test="${param.receivingDepartmentId eq option.value}">selected</c:if>><c:out value="${option.label}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty fieldErrors.receivingDepartmentId}"><div class="text-danger small mt-1"><c:out value="${fieldErrors.receivingDepartmentId}"/></div></c:if>
            </div>
            <div class="col-12 col-md-6">
                <label class="form-label" for="ownerDepartmentIds">Information-owning departments</label>
                <select class="form-select" id="ownerDepartmentIds" name="ownerDepartmentIds" multiple size="4">
                    <c:forEach var="option" items="${departments}">
                        <option value="<c:out value='${option.value}'/>" <c:if test="${selectedOwnerDepartments.contains(option.value)}">selected</c:if>><c:out value="${option.label}"/></option>
                    </c:forEach>
                </select>
                <div class="form-hint mt-1">Select any departments whose information requires review. This is separate from the single receiving department.</div>
                <c:if test="${not empty fieldErrors.ownerDepartmentIds or not empty fieldErrors.informationOwnerDepartmentIds}">
                    <div class="text-danger small mt-1">
                        <c:out value="${fieldErrors.ownerDepartmentIds}"/><c:out value="${fieldErrors.informationOwnerDepartmentIds}"/>
                    </div>
                </c:if>
            </div>
        </div>
        <hr class="my-4">
        <div class="d-flex flex-wrap justify-content-end gap-2">
            <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/tickets">Cancel</a>
            <button class="btn btn-primary px-4" type="submit">Submit for review</button>
        </div>
        <p class="form-hint mt-3 mb-0">Submission starts the configured approval cycle and captures the ticket's initial SLA policy. Required physical documentation may block assignment or work start.</p>
    </form>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
