<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Service unavailable"/>
<%@ include file="/WEB-INF/views/fragments/header.jspf" %>
<section class="row justify-content-center">
    <div class="col-12 col-lg-8">
        <div class="content-card">
            <p class="eyebrow">Request could not be completed</p>
            <h1 class="h3">EITMS is temporarily unavailable</h1>
            <p class="mb-0"><c:out value="${errorMessage}"/></p>
        </div>
    </div>
</section>
<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
