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
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import com.eitms.dao.SlaManagementDao;

@WebListener
public final class ApplicationContextListener implements ServletContextListener {
    private static final Logger LOGGER = Logger.getLogger(ApplicationContextListener.class.getName());
    public static final String DATABASE_PROVIDER_ATTRIBUTE = "eitms.databaseProvider";
    private ScheduledExecutorService notificationWorker;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        DatabaseConnectionProvider provider=DatabaseConnectionProvider.fromEnvironment();
        event.getServletContext().setAttribute(
                DATABASE_PROVIDER_ATTRIBUTE,
                provider);
        notificationWorker=Executors.newSingleThreadScheduledExecutor(r->{
            Thread t=new Thread(r,"eitms-notification-escalation-worker");t.setDaemon(true);return t;});
        notificationWorker.scheduleWithFixedDelay(()->{
            try{new SlaManagementDao(provider).processScheduledNotifications();}
            catch(Exception ex){LOGGER.log(Level.WARNING,"Scheduled notification processing failed; it will retry.",ex);}
        },30,60,TimeUnit.SECONDS);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if(notificationWorker!=null){notificationWorker.shutdown();try{
            if(!notificationWorker.awaitTermination(5,TimeUnit.SECONDS))notificationWorker.shutdownNow();
        }catch(InterruptedException ex){Thread.currentThread().interrupt();notificationWorker.shutdownNow();}}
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
