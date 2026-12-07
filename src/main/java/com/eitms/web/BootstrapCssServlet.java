package com.eitms.web;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/assets/bootstrap.css")
public final class BootstrapCssServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(BootstrapCssServlet.class.getName());
    private static final String RESOURCE =
            "/META-INF/resources/webjars/bootstrap/5.3.3/css/bootstrap.min.css";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try (InputStream input = BootstrapCssServlet.class.getResourceAsStream(RESOURCE)) {
            if (input == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType("text/css");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Cache-Control", "public, max-age=86400");
            input.transferTo(response.getOutputStream());
        } catch (IOException exception) {
            LOGGER.log(Level.SEVERE, "Unable to serve packaged Bootstrap CSS.", exception);
            throw exception;
        }
    }
}
