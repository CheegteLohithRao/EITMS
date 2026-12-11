package com.eitms.web;

import com.eitms.dao.NotificationDao;
import com.eitms.security.CsrfTokens;
import com.eitms.security.SessionUser;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/notifications")
public final class NotificationsServlet extends HttpServlet {
    private static final Logger LOG=Logger.getLogger(NotificationsServlet.class.getName());
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse resp)throws ServletException,IOException{
        SessionUser user=WebSupport.currentUser(req);if(user==null){resp.sendError(401);return;}
        try{
            NotificationDao dao=new NotificationDao(WebSupport.database(getServletContext()));
            int page;try{page=Math.max(1,Integer.parseInt(req.getParameter("page")));}catch(Exception e){page=1;}
            boolean unread="1".equals(req.getParameter("unread"));
            req.setAttribute("notifications",dao.page(user.getUserId(),unread,page,20));
            long count=dao.count(user.getUserId(),unread);req.setAttribute("notificationPages",Math.max(1,(count+19)/20));
            req.setAttribute("unreadNotificationCount",dao.unreadCount(user.getUserId()));
            req.setAttribute("unreadOnly",unread);req.setAttribute("notificationPage",page);
            req.setAttribute("csrfToken",CsrfTokens.ensure(req.getSession(true)));
            req.getRequestDispatcher("/WEB-INF/views/notifications.jsp").forward(req,resp);
        }catch(SQLException ex){LOG.log(Level.WARNING,"Unable to load in-app notifications.",ex);
            WebSupport.forwardError(req,resp,503,"Notifications are temporarily unavailable.");}
    }
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse resp)throws IOException{
        SessionUser user=WebSupport.currentUser(req);if(user==null){resp.sendError(401);return;}
        try{NotificationDao dao=new NotificationDao(WebSupport.database(getServletContext()));
            if("ALL".equals(req.getParameter("action")))dao.markAllRead(user.getUserId());
            else{long id=Long.parseLong(req.getParameter("notificationId"));if(id>0)dao.markRead(user.getUserId(),id);}
            resp.sendRedirect(req.getContextPath()+"/notifications");
        }catch(NumberFormatException ex){resp.sendError(400);}
        catch(SQLException ex){LOG.log(Level.WARNING,"Unable to update notification read state.",ex);resp.sendError(503);}
    }
}
