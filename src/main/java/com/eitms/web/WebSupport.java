package com.eitms.web;

import com.eitms.config.ApplicationContextListener;
import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

public final class WebSupport {
    private WebSupport() {
    }

    public static DatabaseConnectionProvider database(ServletContext context) throws SQLException {
        Object value = context.getAttribute(ApplicationContextListener.DATABASE_PROVIDER_ATTRIBUTE);
        if (value instanceof DatabaseConnectionProvider provider) {
            return provider;
        }
        throw new SQLException("Database connection provider is not initialized.");
    }

    public static SessionUser currentUser(HttpServletRequest request) {
        Object value = request.getAttribute(WebAttributes.CURRENT_USER);
        return value instanceof SessionUser user ? user : null;
    }

    public static AccessContext accessContext(HttpServletRequest request) {
        Object value = request.getAttribute(WebAttributes.ACCESS_CONTEXT);
        return value instanceof AccessContext access ? access : null;
    }

    public static void forwardError(HttpServletRequest request, HttpServletResponse response,
                                    int status, String message)
            throws ServletException, IOException {
        response.setStatus(status);
        request.setAttribute("errorMessage", message);
        request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
    }
}
