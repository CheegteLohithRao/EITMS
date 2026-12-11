package com.eitms.web;

import com.eitms.dao.AdminManagementDao;
import com.eitms.security.AccessContext;
import com.eitms.security.CsrfTokens;
import com.eitms.security.SessionUser;
import com.eitms.service.AdminManagementService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(urlPatterns={"/admin/users","/admin/departments"})
public final class AdminManagementServlet extends HttpServlet {
    private static final Logger LOGGER=Logger.getLogger(AdminManagementServlet.class.getName());
    private static final String USERS="/WEB-INF/views/admin-users.jsp";
    private static final String DEPARTMENTS="/WEB-INF/views/admin-departments.jsp";

    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response)
            throws ServletException,IOException{
        load(request,response,null,null,null);}

    @Override protected void doPost(HttpServletRequest request,HttpServletResponse response)
            throws ServletException,IOException{
        SessionUser actor=WebSupport.currentUser(request);AccessContext access=WebSupport.accessContext(request);
        if(actor==null||access==null){response.sendError(HttpServletResponse.SC_UNAUTHORIZED);return;}
        String path=request.getServletPath();
        try{
            AdminManagementService service=service(request);
            if("/admin/departments".equals(path)){
                Long id=optionalLong(request.getParameter("departmentId"));
                Long hod=optionalLong(request.getParameter("hodUserId"));
                service.saveDepartment(actor,access,id,request.getParameter("code"),request.getParameter("name"),
                        request.getParameter("description"),"ACTIVE".equals(request.getParameter("status")),hod);
                load(request,response,"Department saved.",null,null);return;
            }
            String action=request.getParameter("action");
            if("RESET_PASSWORD".equals(action)){
                long id=Long.parseLong(request.getParameter("userId"));
                String temporary=service.resetPassword(actor,access,id);
                load(request,response,"Password reset. Copy this temporary password now; it will not be shown again.",null,temporary);return;
            }
            if("CREATE".equals(action)){
                Long dept=optionalLong(request.getParameter("departmentId"));
                String temporary=service.createUser(actor,access,dept,request.getParameter("employeeCode"),
                        request.getParameter("fullName"),request.getParameter("email"),
                        Arrays.asList(request.getParameterValues("roles")==null?new String[0]:request.getParameterValues("roles")),
                        "ACTIVE".equals(request.getParameter("status")));
                load(request,response,"User created. Copy this temporary password now; it will not be shown again.",null,temporary);return;
            }
            if("UPDATE".equals(action)){
                service.editUser(actor,access,Long.parseLong(request.getParameter("userId")),
                        optionalLong(request.getParameter("departmentId")),request.getParameter("employeeCode"),
                        request.getParameter("fullName"),request.getParameter("email"),
                        Arrays.asList(request.getParameterValues("roles")==null?new String[0]:request.getParameterValues("roles")),
                        request.getParameter("status"));
                load(request,response,"User updated.",null,null);return;
            }
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        }catch(SecurityException ex){response.sendError(HttpServletResponse.SC_FORBIDDEN);}
        catch(IllegalArgumentException ex){load(request,response,null,ex.getMessage(),null);}
        catch(SQLException ex){LOGGER.log(Level.SEVERE,"Unable to save organization administration changes.",ex);
            WebSupport.forwardError(request,response,HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "The administration change could not be saved.");}
    }

    private void load(HttpServletRequest request,HttpServletResponse response,String message,String error,
                      String temporaryPassword)
            throws ServletException,IOException{
        SessionUser actor=WebSupport.currentUser(request);AccessContext access=WebSupport.accessContext(request);
        if(actor==null||access==null){response.sendError(HttpServletResponse.SC_UNAUTHORIZED);return;}
        try{
            AdminManagementService service=service(request);
            String path=request.getServletPath();int currentPage=parsePage(request.getParameter("page"));
            if(message!=null)request.setAttribute("successMessage",message);
            if(error!=null)request.setAttribute("adminError",error);
            if(temporaryPassword!=null)request.setAttribute("temporaryPassword",temporaryPassword);
            request.setAttribute(WebAttributes.CSRF_TOKEN,CsrfTokens.ensure(request.getSession(true)));
            if("/admin/departments".equals(path)){
                String search=value(request.getParameter("q")),status=value(request.getParameter("status"));
                request.setAttribute("departments",service.departments(actor,access,search,status,currentPage));
                request.setAttribute("pages",service.departmentPages(actor,access,search,status));
                request.setAttribute("departmentSearch",search);request.setAttribute("departmentStatus",status);
                request.setAttribute("hodOptions",service.hodOptions(actor,access));
                request.setAttribute("departmentOptions",service.departmentOptions(actor,access));
                request.setAttribute("pageTitle","Department management");
                request.getRequestDispatcher(DEPARTMENTS).forward(request,response);
            }else{
                String search=value(request.getParameter("q")),role=value(request.getParameter("role")),
                        status=value(request.getParameter("status"));Long department=optionalLong(request.getParameter("department"));
                request.setAttribute("users",service.users(actor,access,search,role,status,department,currentPage));
                request.setAttribute("pages",service.userPages(actor,access,search,role,status,department));
                request.setAttribute("departments",service.departmentOptions(actor,access));
                request.setAttribute("userSearch",search);request.setAttribute("userRole",role);
                request.setAttribute("userStatus",status);request.setAttribute("userDepartment",department);
                request.setAttribute("pageTitle","User management");
                request.getRequestDispatcher(USERS).forward(request,response);
            }
        }catch(SecurityException ex){response.sendError(HttpServletResponse.SC_FORBIDDEN);}
        catch(SQLException ex){LOGGER.log(Level.SEVERE,"Unable to load organization administration.",ex);
            WebSupport.forwardError(request,response,HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Organization administration is temporarily unavailable.");}
    }
    private static AdminManagementService service(HttpServletRequest r)throws SQLException{
        var provider=WebSupport.database(r.getServletContext());return new AdminManagementService(provider,new AdminManagementDao(provider));}
    private static int parsePage(String v){try{return Math.max(1,Integer.parseInt(v));}catch(Exception e){return 1;}}
    private static String value(String v){return v==null?"":v;}
    private static Long optionalLong(String value){if(value==null||value.isBlank())return null;long n=Long.parseLong(value);return n<=0?null:n;}
}
