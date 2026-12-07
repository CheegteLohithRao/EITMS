package com.eitms.web;

import com.eitms.config.ApplicationContextListener;
import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.AccountDao;
import com.eitms.security.CsrfTokens;
import com.eitms.security.SessionUser;
import com.eitms.service.AuthenticationService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/login")
public final class LoginServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(LoginServlet.class.getName());
    private static final String VIEW = "/WEB-INF/views/login.jsp";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(true);
        request.setAttribute(WebAttributes.CSRF_TOKEN, CsrfTokens.ensure(session));
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        DatabaseConnectionProvider connections = connectionProvider();
        if (connections == null) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }

        try {
            AuthenticationService authentication =
                    new AuthenticationService(new AccountDao(connections));
            Optional<SessionUser> user = authentication.authenticate(email, password);
            if (user.isEmpty()) {
                request.setAttribute("loginError", "Email or password is not valid.");
                request.setAttribute(WebAttributes.CSRF_TOKEN,
                        CsrfTokens.ensure(request.getSession(true)));
                request.getRequestDispatcher(VIEW).forward(request, response);
                return;
            }

            HttpSession session = request.getSession(true);
            request.changeSessionId();
            session = request.getSession(false);
            session.setAttribute(WebAttributes.SESSION_USER, user.get());
            CsrfTokens.rotate(session);
            response.sendRedirect(request.getContextPath() + "/dashboard");
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Login could not reach the configured database.", exception);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    private DatabaseConnectionProvider connectionProvider() {
        Object provider = getServletContext()
                .getAttribute(ApplicationContextListener.DATABASE_PROVIDER_ATTRIBUTE);
        return provider instanceof DatabaseConnectionProvider databaseProvider
                ? databaseProvider
                : null;
    }
}
