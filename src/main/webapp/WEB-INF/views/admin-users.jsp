<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="pageTitle" value="User management"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="page-heading d-flex justify-content-between flex-wrap gap-3">
    <div><p class="eyebrow mb-2">Organization administration</p><h1>User management</h1><p>Maintain employee, HoD, technician and administrator identities with scoped role history.</p></div>
    <a class="btn btn-outline-primary align-self-start" href="${pageContext.request.contextPath}/admin/departments">Manage departments</a>
</section>
<c:if test="${not empty successMessage}"><div class="alert alert-success"><c:out value="${successMessage}"/></div></c:if>
<c:if test="${not empty adminError}"><div class="alert alert-danger"><c:out value="${adminError}"/></div></c:if>
<c:if test="${not empty temporaryPassword}"><div class="alert alert-warning"><strong>Temporary password (shown once):</strong>
    <code class="user-select-all"><c:out value="${temporaryPassword}"/></code></div></c:if>
<section class="content-card mb-4"><h2 class="h5">Create account</h2>
    <form method="post" action="${pageContext.request.contextPath}/admin/users" class="row g-3">
        <input type="hidden" name="_csrf" value="<c:out value='${sessionScope["eitms.csrfToken"]}'/>"><input type="hidden" name="action" value="CREATE">
        <div class="col-md-3"><label class="form-label">Full name<input class="form-control" name="fullName" maxlength="160" required></label></div>
        <div class="col-md-3"><label class="form-label">Email<input class="form-control" type="email" name="email" maxlength="254" required></label></div>
        <div class="col-md-2"><label class="form-label">Employee code<input class="form-control" name="employeeCode" maxlength="40"></label></div>
        <div class="col-md-2"><label class="form-label">Department<select class="form-select" name="departmentId"><option value="">Organization</option><c:forEach var="d" items="${departments}"><option value="${d.departmentId}"><c:out value="${d.name}"/>${d.active?'':' (inactive)'}</option></c:forEach></select></label></div>
        <div class="col-md-2"><label class="form-label">Account<select class="form-select" name="status"><option value="ACTIVE">Active</option><option value="DISABLED">Disabled</option></select></label></div>
        <div class="col-12"><span class="form-label d-block">Roles</span>
            <c:forEach var="role" items="${['EMPLOYEE','HOD','TECHNICIAN','ADMIN']}"><label class="form-check form-check-inline"><input class="form-check-input" type="checkbox" name="roles" value="${role}" ${role eq 'EMPLOYEE'?'checked':''}><span class="form-check-label"><c:out value="${role}"/></span></label></c:forEach>
        </div><div class="col-12"><button class="btn btn-primary">Create account and generate temporary password</button></div>
    </form>
</section>
<section class="content-card"><h2 class="h5">Accounts</h2>
    <form class="row g-2 mb-3" method="get" action="${pageContext.request.contextPath}/admin/users">
        <div class="col-lg-4"><label class="visually-hidden">Search users</label><input class="form-control" name="q" value="<c:out value='${userSearch}'/>" placeholder="Search name, email, employee code"></div>
        <div class="col-md-3"><select class="form-select" name="role"><option value="ALL">All roles</option><c:forEach var="r" items="${['ADMIN','HOD','EMPLOYEE','TECHNICIAN']}"><option value="${r}" ${userRole eq r?'selected':''}><c:out value="${r}"/></option></c:forEach></select></div>
        <div class="col-md-3"><select class="form-select" name="status"><option value="ALL">All account statuses</option><c:forEach var="s" items="${['ACTIVE','INVITED','SUSPENDED','DISABLED']}"><option value="${s}" ${userStatus eq s?'selected':''}><c:out value="${s}"/></option></c:forEach></select></div>
        <div class="col-md-2"><button class="btn btn-outline-primary">Filter</button></div>
        <div class="col-md-5"><select class="form-select" name="department"><option value="">All departments</option><c:forEach var="d" items="${departments}"><option value="${d.departmentId}" ${userDepartment eq d.departmentId?'selected':''}><c:out value="${d.name}"/></option></c:forEach></select></div>
    </form>
    <div class="table-responsive"><table class="table table-hover align-middle"><thead><tr><th>User</th><th>Department</th><th>Roles</th><th>Status</th><th>Actions</th></tr></thead><tbody>
    <c:forEach var="u" items="${users}"><tr>
        <td><strong><c:out value="${u.fullName}"/></strong><div class="small text-secondary"><c:out value="${u.email}"/> · <c:out value="${u.employeeCode}"/></div></td>
        <td><c:out value="${u.departmentName}"/></td><td><c:out value="${u.roles}"/></td><td><span class="badge ${u.status eq 'ACTIVE'?'text-bg-success':'text-bg-secondary'}"><c:out value="${u.status}"/></span></td>
        <td><div class="d-flex gap-2 flex-wrap"><details><summary class="btn btn-sm btn-outline-secondary">Edit</summary>
            <form method="post" action="${pageContext.request.contextPath}/admin/users" class="mt-2 p-3 border rounded">
                <input type="hidden" name="_csrf" value="<c:out value='${sessionScope["eitms.csrfToken"]}'/>"><input type="hidden" name="action" value="UPDATE"><input type="hidden" name="userId" value="${u.userId}">
                <label class="form-label">Full name<input class="form-control" name="fullName" maxlength="160" value="<c:out value='${u.fullName}'/>" required></label>
                <label class="form-label">Email<input class="form-control" type="email" name="email" maxlength="254" value="<c:out value='${u.email}'/>" required></label>
                <label class="form-label">Employee code<input class="form-control" name="employeeCode" maxlength="40" value="<c:out value='${u.employeeCode}'/>"/></label>
                <label class="form-label">Department<select class="form-select" name="departmentId"><option value="">Organization</option><c:forEach var="d" items="${departments}"><option value="${d.departmentId}" ${u.departmentId eq d.departmentId?'selected':''}><c:out value="${d.name}"/></option></c:forEach></select></label>
                <label class="form-label">Status<select class="form-select" name="status"><c:forEach var="s" items="${['ACTIVE','INVITED','SUSPENDED','DISABLED']}"><option value="${s}" ${u.status eq s?'selected':''}><c:out value="${s}"/></option></c:forEach></select></label>
                <span class="form-label d-block">Roles</span><c:forEach var="role" items="${['ADMIN','HOD','EMPLOYEE','TECHNICIAN']}"><label class="form-check"><input class="form-check-input" type="checkbox" name="roles" value="${role}" ${fn:contains(u.roles,role)?'checked':''}><span class="form-check-label"><c:out value="${role}"/></span></label></c:forEach>
                <button class="btn btn-primary btn-sm mt-2">Save account</button>
            </form></details>
            <form method="post" action="${pageContext.request.contextPath}/admin/users">
                <input type="hidden" name="_csrf" value="<c:out value='${sessionScope["eitms.csrfToken"]}'/>"><input type="hidden" name="action" value="RESET_PASSWORD"><input type="hidden" name="userId" value="${u.userId}"><button class="btn btn-sm btn-outline-danger">Reset password</button>
            </form></div></td>
    </tr></c:forEach>
    <c:if test="${empty users}"><tr><td colspan="5" class="text-secondary">No accounts match this filter.</td></tr></c:if>
    </tbody></table></div>
    <nav aria-label="User pages"><ul class="pagination pagination-sm"><c:forEach begin="1" end="${pages}" var="p"><li class="page-item ${p eq param.page or (empty param.page and p eq 1)?'active':''}"><c:url var="pageUrl" value="/admin/users"><c:param name="q" value="${userSearch}"/><c:param name="role" value="${userRole}"/><c:param name="status" value="${userStatus}"/><c:if test="${not empty userDepartment}"><c:param name="department" value="${userDepartment}"/></c:if><c:param name="page" value="${p}"/></c:url><a class="page-link" href="${pageUrl}"><c:out value="${p}"/></a></li></c:forEach></ul></nav>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
