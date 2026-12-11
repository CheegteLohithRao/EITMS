package com.eitms.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebListener
public final class ApplicationContextListener implements ServletContextListener {
    private static final Logger LOGGER = Logger.getLogger(ApplicationContextListener.class.getName());
    public static final String DATABASE_PROVIDER_ATTRIBUTE = "eitms.databaseProvider";

    @Override
    public void contextInitialized(ServletContextEvent event) {
        event.getServletContext().setAttribute(
                DATABASE_PROVIDER_ATTRIBUTE,
                DatabaseConnectionProvider.fromEnvironment());
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        com.mysql.cj.jdbc.AbandonedConnectionCleanupThread.uncheckedShutdown();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == getClass().getClassLoader()) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException exception) {
                    LOGGER.log(Level.SEVERE, "Unable to deregister the application JDBC driver.", exception);
                }
            }
        }
    }
}
