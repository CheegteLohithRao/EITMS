package com.eitms.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public final class ApplicationContextListener implements ServletContextListener {
    public static final String DATABASE_PROVIDER_ATTRIBUTE = "eitms.databaseProvider";

    @Override
    public void contextInitialized(ServletContextEvent event) {
        event.getServletContext().setAttribute(
                DATABASE_PROVIDER_ATTRIBUTE,
                DatabaseConnectionProvider.fromEnvironment());
    }
}
