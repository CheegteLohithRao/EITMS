package com.eitms.web;

import com.eitms.config.ApplicationContextListener;
import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.AccountDao;
import com.eitms.dao.NotificationDao;
import com.eitms.security.AccessContext;
import com.eitms.security.CsrfTokens;
import com.eitms.security.SessionUser;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebFilter("/*")
public final class SecurityFilter implements Filter {
    private static final Logger LOGGER = Logger.getLogger(SecurityFilter.class.getName());
    private static final String CSP = "default-src 'self'; style-src 'self'; script-src 'self'; "
            + "img-src 'self' data:; font-src 'self'; object-src 'none'; "
            + "base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    private DatabaseConnectionProvider connections;

    @Override
    public void init(FilterConfig filterConfig) {
        Object provider = filterConfig.getServletContext()
                .getAttribute(ApplicationContextListener.DATABASE_PROVIDER_ATTRIBUTE);
        if (provider instanceof DatabaseConnectionProvider databaseProvider) {
            connections = databaseProvider;
        }
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        setSecurityHeaders(httpResponse);

        String contextPath = httpRequest.getContextPath();
        String path = httpRequest.getRequestURI().substring(contextPath.length());
        if (isPublic(path)) {
            if ("POST".equalsIgnoreCase(httpRequest.getMethod())
                    && !CsrfTokens.isValid(httpRequest, httpRequest.getSession(false))) {
                httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = httpRequest.getSession(false);
        Object value = session == null ? null : session.getAttribute(WebAttributes.SESSION_USER);
        if (!(value instanceof SessionUser sessionUser)) {
            httpResponse.sendRedirect(contextPath + "/login");
            return;
        }
        if ("POST".equalsIgnoreCase(httpRequest.getMethod())
                && !CsrfTokens.isValid(httpRequest, session)) {
            httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if ("/logout".equals(path)) {
            httpRequest.setAttribute(WebAttributes.CURRENT_USER, sessionUser);
            chain.doFilter(request, response);
            return;
        }
        if (connections == null) {
            httpResponse.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }

        try {
            AccountDao accounts = new AccountDao(connections);
            Optional<SessionUser> activeUser = accounts.findActiveUser(sessionUser.getUserId());
            if (activeUser.isEmpty()) {
                session.invalidate();
                httpResponse.sendRedirect(contextPath + "/login?expired=1");
                return;
            }
            AccessContext access = accounts.loadAccessContext(sessionUser.getUserId());
            if (!access.hasAnyRole()) {
                session.invalidate();
                httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            httpRequest.setAttribute(WebAttributes.CURRENT_USER, activeUser.get());
            httpRequest.setAttribute(WebAttributes.ACCESS_CONTEXT, access);
            httpRequest.setAttribute("isHod", !access.departmentsForRole("HOD").isEmpty());
            httpRequest.setAttribute("isTechnician", !access.departmentsForRole("TECHNICIAN").isEmpty());
            httpRequest.setAttribute("isOrganizationAdmin", access.hasOrganizationRole("ADMIN"));
            httpRequest.setAttribute("unreadNotificationCount",
                    new NotificationDao(connections).unreadCount(sessionUser.getUserId()));
            chain.doFilter(request, response);
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Unable to refresh authenticated user authorization.", exception);
            httpResponse.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    private static boolean isPublic(String path) {
        return path.equals("/")
                || path.equals("/index.jsp")
                || path.equals("/login")
                || path.equals("/health/db")
                || path.startsWith("/assets/");
    }

    private static void setSecurityHeaders(HttpServletResponse response) {
        response.setHeader("Content-Security-Policy", CSP);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Cache-Control", "no-store");
    }
}
