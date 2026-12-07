package com.eitms.web;

import com.eitms.config.ApplicationContextListener;
import com.eitms.config.DatabaseConnectionProvider;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/health/db")
public final class DatabaseHealthServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(DatabaseHealthServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        DatabaseConnectionProvider connections = connectionProvider();
        if (connections == null || !connections.isConfigured()) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.getWriter().write("{\"status\":\"DOWN\",\"reason\":\"Database is not configured\"}");
            return;
        }

        try (Connection connection = connections.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeQuery("SELECT 1").close();
            response.getWriter().write("{\"status\":\"UP\"}");
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "Database health check failed.", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.getWriter().write("{\"status\":\"DOWN\",\"reason\":\"Database connection failed\"}");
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
