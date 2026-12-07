<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Sign in"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="row justify-content-center">
    <div class="col-12 col-md-8 col-lg-5">
        <div class="page-heading text-center">
            <p class="eyebrow">Secure access</p>
            <h1>Sign in to EITMS</h1>
            <p>Use your provisioned enterprise account.</p>
        </div>
        <div class="content-card">
            <c:if test="${not empty loginError}">
                <div class="alert alert-danger" role="alert"><c:out value="${loginError}"/></div>
            </c:if>
            <c:if test="${param.loggedOut eq '1'}">
                <div class="alert alert-success" role="status">You have signed out.</div>
            </c:if>
            <c:if test="${param.expired eq '1'}">
                <div class="alert alert-warning" role="status">Your session is no longer active. Please sign in again.</div>
            </c:if>
            <form method="post" action="${pageContext.request.contextPath}/login">
                <input type="hidden" name="_csrf" value="<c:out value='${csrfToken}'/>">
                <div class="mb-3">
                    <label class="form-label" for="email">Email address</label>
                    <input class="form-control" id="email" name="email" type="email"
                           autocomplete="username" maxlength="254" required
                           value="<c:out value='${param.email}'/>">
                </div>
                <div class="mb-3">
                    <label class="form-label" for="password">Password</label>
                    <input class="form-control" id="password" name="password" type="password"
                           autocomplete="current-password" required>
                </div>
                <button class="btn btn-primary w-100" type="submit">Sign in</button>
            </form>
            <p class="form-hint mt-3 mb-0">
                Seeded validation accounts do not have configured password hashes. An administrator must
                provision credentials before those accounts can sign in.
            </p>
        </div>
    </div>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
