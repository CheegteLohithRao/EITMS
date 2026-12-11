package com.eitms.service;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.dao.ReportingDao;
import com.eitms.model.*;
import com.eitms.security.*;
import java.sql.SQLException;
import java.util.*;

public final class ReportingService {
    private final ReportingDao dao;
    public ReportingService(DatabaseConnectionProvider c){dao=new ReportingDao(c);}
    public ReportingDao.ReportData dashboard(SessionUser user,AccessContext access,ReportFilter filter)throws SQLException{
        return dao.dashboard(scope(user,access,filter),filter);
    }
    public List<ReportTicket> page(SessionUser user,AccessContext access,ReportFilter filter,int page)throws SQLException{
        return dao.page(scope(user,access,filter),filter,Math.max(0,page-1),25);
    }
    public byte[] export(SessionUser user,AccessContext access,ReportFilter filter)throws Exception{
        ReportingDao.Scope scope=scope(user,access,filter);
        List<ReportTicket> rows=dao.exportRows(scope,filter,10000);
        return ReportWorkbook.create(rows,dao.dashboard(scope,filter),filter,java.time.Instant.now(),scope.role());
    }
    static ReportingDao.Scope scope(SessionUser user,AccessContext access,ReportFilter filter){
        if(user==null||access==null)throw new SecurityException("Sign in to view reports.");
        boolean admin=access.hasOrganizationRole("ADMIN");Set<Long> hod=access.departmentsForRole("HOD");
        Set<Long> tech=access.departmentsForRole("TECHNICIAN");
        String role=admin?"ADMIN":!hod.isEmpty()?"HOD":!tech.isEmpty()?"TECHNICIAN":"EMPLOYEE";
        if(!admin&&hod.isEmpty()&&tech.isEmpty()&&access.departmentsForRole("EMPLOYEE").isEmpty())
            throw new SecurityException("No supported report role is assigned.");
        Set<Long> departments=role.equals("HOD")?hod:role.equals("TECHNICIAN")?tech:Set.of();
        if(filter.departmentId()!=null&&!admin&&!departments.isEmpty()&&!departments.contains(filter.departmentId()))
            throw new SecurityException("The department filter is outside your authorized scope.");
        if(filter.departmentId()!=null&&!admin&&departments.isEmpty()&&role.equals("EMPLOYEE")){
            // Employee reports stay limited to personally submitted tickets; department filter cannot broaden visibility.
        }
        return new ReportingDao.Scope(admin,departments,role,user.getUserId());
    }
}
