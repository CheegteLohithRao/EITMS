<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>EITMS | Enterprise Internal Ticket Management System</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/bootstrap.css">
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/app.css">
</head>
<body>
<header class="site-header">
    <div class="container d-flex align-items-center justify-content-between py-3">
        <a class="brand-lockup" href="${pageContext.request.contextPath}/" aria-label="EITMS home">
            <span class="brand-mark">E</span>
            <span><strong>EITMS</strong><small>Enterprise Services</small></span>
        </a>
        <a class="btn btn-light btn-sm fw-semibold" href="${pageContext.request.contextPath}/login">Sign in</a>
    </div>
</header>
<main class="container landing-main">
    <section class="landing-card">
        <span class="status-pill"><span class="status-dot"></span> Development build</span>
        <p class="eyebrow mt-4 mb-2">Enterprise Internal Ticket Management System</p>
        <h1>Welcome to EITMS</h1>
        <p class="lead-copy">
            A centralized platform for enterprise teams to submit, review and track internal service requests.
            EITMS is being developed to make cross-department support work clear, accountable and easier to follow.
        </p>
        <div class="landing-actions">
            <a class="btn btn-primary px-4" href="${pageContext.request.contextPath}/login">Open EITMS</a>
            <a class="text-link" href="${pageContext.request.contextPath}/health/db">Check database health</a>
        </div>
        <div class="landing-note">
            <strong>Initial application milestone</strong>
            <span>Authentication and ticket workflows are available to provisioned accounts.</span>
        </div>
    </section>
</main>
<footer class="site-footer">
    <div class="container py-3">EITMS <span aria-hidden="true">&middot;</span> Internal service request platform</div>
</footer>
</body>
</html>
