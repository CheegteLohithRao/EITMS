package com.eitms.web;

import com.eitms.dao.ReferenceDataDao;
import com.eitms.model.ReportFilter;
import com.eitms.security.AccessContext;
import com.eitms.security.SessionUser;
import com.eitms.service.ReportingService;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(urlPatterns={"/reports","/reports/export"})
public final class ReportingServlet extends HttpServlet {
    private static final Logger LOG=Logger.getLogger(ReportingServlet.class.getName());
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse resp)throws ServletException,IOException{
        SessionUser user=WebSupport.currentUser(req);AccessContext access=WebSupport.accessContext(req);
        if(user==null||access==null){resp.sendError(401);return;}
        try{
            var db=WebSupport.database(getServletContext());ReportingService service=new ReportingService(db);
            ReportFilter f=ReportFilter.of(req.getParameter("start"),req.getParameter("end"),req.getParameter("department"),req.getParameter("priority"),req.getParameter("requestType"),req.getParameter("status"),req.getParameter("q"));
            if("/reports/export".equals(req.getServletPath())){
                byte[] bytes=service.export(user,access,f);resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                resp.setHeader("Content-Disposition","attachment; filename=\"eitms-report.xlsx\"");resp.setContentLength(bytes.length);resp.getOutputStream().write(bytes);return;
            }
            int page;try{page=Math.max(1,Integer.parseInt(req.getParameter("page")));}catch(Exception e){page=1;}
            var data=service.dashboard(user,access,f);req.setAttribute("report",data);
            req.setAttribute("reportTickets",service.page(user,access,f,page));req.setAttribute("reportFilter",f);
            req.setAttribute("reportPage",page);req.setAttribute("reportPages",Math.max(1,(data.total()+24)/25));
            req.setAttribute("requestTypes",new ReferenceDataDao(db).requestTypes());
            var departmentOptions=new ReferenceDataDao(db).departments();
            if(!access.hasOrganizationRole("ADMIN")){
                var allowed=access.departmentsForRole("HOD");if(allowed.isEmpty())allowed=access.departmentsForRole("TECHNICIAN");
                if(allowed.isEmpty()&&user.getHomeDepartmentId()!=null)allowed=java.util.Set.of(user.getHomeDepartmentId());
                final var visible=allowed;departmentOptions=departmentOptions.stream().filter(d->visible.contains(Long.valueOf(d.getValue()))).toList();
            }
            req.setAttribute("departments",departmentOptions);
            req.getRequestDispatcher("/WEB-INF/views/reports.jsp").forward(req,resp);
        }catch(SecurityException e){resp.sendError(403);}
        catch(IllegalArgumentException e){resp.sendError(400,e.getMessage());}
        catch(SQLException e){LOG.log(Level.SEVERE,"Report query failed.",e);WebSupport.forwardError(req,resp,503,"Reports are temporarily unavailable.");}
        catch(Exception e){LOG.log(Level.SEVERE,"Report generation failed.",e);WebSupport.forwardError(req,resp,503,"The report could not be generated.");}
    }
}
