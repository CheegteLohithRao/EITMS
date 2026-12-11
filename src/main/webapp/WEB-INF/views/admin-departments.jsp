<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Department management"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading d-flex justify-content-between flex-wrap gap-3">
    <div><p class="eyebrow mb-2">Organization administration</p><h1>Department management</h1>
        <p>Create and maintain departments, retain historical references, and designate department HoDs.</p></div>
    <a class="btn btn-outline-primary align-self-start" href="${pageContext.request.contextPath}/admin/users">Manage users</a>
</section>
<c:if test="${not empty successMessage}"><div class="alert alert-success"><c:out value="${successMessage}"/></div></c:if>
<c:if test="${not empty adminError}"><div class="alert alert-danger"><c:out value="${adminError}"/></div></c:if>
<c:if test="${not empty temporaryPassword}"><div class="alert alert-warning"><strong>Temporary password (shown once):</strong>
    <code class="user-select-all"><c:out value="${temporaryPassword}"/></code></div></c:if>
<section class="content-card mb-4">
    <h2 class="h5">Add a department</h2><p class="text-secondary">New departments start inactive. Create or assign its HoD, then activate it.</p>
    <form method="post" action="${pageContext.request.contextPath}/admin/departments" class="row g-3">
        <input type="hidden" name="_csrf" value="<c:out value='${sessionScope["eitms.csrfToken"]}'/>">
        <div class="col-md-3"><label class="form-label" for="newCode">Code</label><input class="form-control" id="newCode" name="code" maxlength="32" required></div>
        <div class="col-md-4"><label class="form-label" for="newName">Department name</label><input class="form-control" id="newName" name="name" maxlength="120" required></div>
        <div class="col-md-5"><label class="form-label" for="newDescription">Description</label><input class="form-control" id="newDescription" name="description" maxlength="500"></div>
        <div class="col-12"><input type="hidden" name="status" value="INACTIVE"><button class="btn btn-primary" type="submit">Create inactive department</button></div>
    </form>
</section>
<section class="content-card">
    <h2 class="h5">Departments</h2>
    <form class="row g-2 mb-3" method="get" action="${pageContext.request.contextPath}/admin/departments">
        <div class="col-md-6"><label class="visually-hidden" for="departmentQuery">Search departments</label><input class="form-control" id="departmentQuery" name="q" value="<c:out value='${departmentSearch}'/>" placeholder="Search name or code"></div>
        <div class="col-md-3"><select class="form-select" name="status" aria-label="Department status"><option value="ALL">All statuses</option><option value="ACTIVE" ${departmentStatus eq 'ACTIVE'?'selected':''}>Active</option><option value="INACTIVE" ${departmentStatus eq 'INACTIVE'?'selected':''}>Inactive</option></select></div>
        <div class="col-md-3"><button class="btn btn-outline-primary">Search</button></div>
    </form>
    <div class="table-responsive"><table class="table table-hover align-middle"><thead><tr><th>Department</th><th>HoD</th><th>Employees</th><th>Technicians</th><th>Status</th><th>Manage</th></tr></thead><tbody>
    <c:forEach var="d" items="${departments}"><tr>
        <td><strong><c:out value="${d.name}"/></strong><div class="small text-secondary"><c:out value="${d.code}"/> · <c:out value="${d.description}"/></div></td>
        <td><c:out value="${d.hodName}"/></td><td><c:url var="employeesUrl" value="/admin/users"><c:param name="department" value="${d.departmentId}"/><c:param name="role" value="EMPLOYEE"/></c:url><a href="${employeesUrl}"><c:out value="${d.employeeCount}"/> employees</a></td><td><c:url var="techniciansUrl" value="/admin/users"><c:param name="department" value="${d.departmentId}"/><c:param name="role" value="TECHNICIAN"/></c:url><a href="${techniciansUrl}"><c:out value="${d.technicianCount}"/> technicians</a></td>
        <td><span class="badge ${d.active?'text-bg-success':'text-bg-secondary'}"><c:out value="${d.active?'Active':'Inactive'}"/></span></td>
        <td><details><summary class="btn btn-sm btn-outline-secondary">Edit</summary>
            <form method="post" action="${pageContext.request.contextPath}/admin/departments" class="mt-2 p-3 border rounded">
                <input type="hidden" name="_csrf" value="<c:out value='${sessionScope["eitms.csrfToken"]}'/>"><input type="hidden" name="departmentId" value="${d.departmentId}">
                <label class="form-label">Code<input class="form-control" name="code" maxlength="32" value="<c:out value='${d.code}'/>" required></label>
                <label class="form-label">Name<input class="form-control" name="name" maxlength="120" value="<c:out value='${d.name}'/>" required></label>
                <label class="form-label">Description<input class="form-control" name="description" maxlength="500" value="<c:out value='${d.description}'/>"/></label>
                <label class="form-label">Department HoD<select class="form-select" name="hodUserId"><option value="" <c:if test="${empty d.hodUserId}">selected</c:if>>No HoD (department must stay inactive)</option>
                    <c:forEach var="h" items="${hodOptions}"><c:if test="${h.departmentId eq d.departmentId}"><option value="${h.userId}" ${h.userId eq d.hodUserId?'selected':''}><c:out value="${h.fullName}"/> · <c:out value="${h.email}"/></option></c:if></c:forEach>
                </select></label>
                <label class="form-label">Status<select class="form-select" name="status"><option value="INACTIVE" ${not d.active?'selected':''}>Inactive</option><option value="ACTIVE" ${d.active?'selected':''}>Active</option></select></label>
                <button class="btn btn-primary btn-sm">Save</button>
            </form></details></td>
    </tr></c:forEach>
    <c:if test="${empty departments}"><tr><td colspan="6" class="text-secondary">No departments match this filter.</td></tr></c:if>
    </tbody></table></div>
    <nav aria-label="Department pages"><ul class="pagination pagination-sm"><c:forEach begin="1" end="${pages}" var="p"><li class="page-item ${p eq param.page or (empty param.page and p eq 1)?'active':''}"><c:url var="pageUrl" value="/admin/departments"><c:param name="q" value="${departmentSearch}"/><c:param name="status" value="${departmentStatus}"/><c:param name="page" value="${p}"/></c:url><a class="page-link" href="${pageUrl}"><c:out value="${p}"/></a></li></c:forEach></ul></nav>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
