package com.eitms.service;

import com.eitms.dao.ReportingDao;
import com.eitms.model.ReportFilter;
import com.eitms.model.ReportTicket;
import com.eitms.security.*;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class ReportingServiceTest {
    @Test void employeeReportScopeIsAlwaysPersonal(){
        var user=new SessionUser(42,7L,"Employee","e@example.test","Dept");
        var access=new AccessContext(List.of(new RoleAssignment(1,"EMPLOYEE","DEPARTMENT",7L)),List.of());
        var scope=ReportingService.scope(user,access,ReportFilter.of(null,null,null,null,null,null,null));
        assertEquals("EMPLOYEE",scope.role());assertEquals(42,scope.userId());assertFalse(scope.admin());
    }
    @Test void hodCannotFilterOutsideAssignedDepartments(){
        var user=new SessionUser(42,7L,"HoD","h@example.test","Dept");
        var access=new AccessContext(List.of(new RoleAssignment(2,"HOD","DEPARTMENT",7L)),List.of());
        assertThrows(SecurityException.class,()->ReportingService.scope(user,access,
                ReportFilter.of(null,null,"8",null,null,null,null)));
        assertEquals(Set.of(7L),ReportingService.scope(user,access,ReportFilter.of(null,null,"7",null,null,null,null)).departments());
    }
    @Test void datesAndPriorityFiltersAreValidated(){
        assertThrows(IllegalArgumentException.class,()->ReportFilter.of("2026-02-02","2026-02-01",null,null,null,null,null));
        assertThrows(IllegalArgumentException.class,()->ReportFilter.of(null,null,null,"P9",null,null,null));
        var filter=ReportFilter.of("2026-01-01","2026-01-31",null,"P1",null,"CLOSED","abc");
        assertEquals("P1",filter.priority());assertEquals("CLOSED",filter.status());
    }
    @Test void workbookIsAReadableXlsxWithTicketWorksheetAndHeaders()throws Exception{
        var ticket=new ReportTicket(1,"EITMS-1","Example","A User","A","B","Incident","P1","CLOSED",
                Instant.parse("2026-01-01T00:00:00Z"),Instant.parse("2026-01-02T00:00:00Z"),null,false);
        var empty=List.<java.util.Map<String,Object>>of();
        var data=new ReportingDao.ReportData(1,0,0,0,1,0,0,0,0,0,0,0,100,0,empty,empty,empty,empty,empty,empty);
        byte[] bytes=ReportWorkbook.create(List.of(ticket),data,ReportFilter.of(null,null,null,null,null,null,null),Instant.EPOCH,"ADMIN");
        try(var book=WorkbookFactory.create(new ByteArrayInputStream(bytes))){
            var sheet=book.getSheet("Tickets");assertNotNull(sheet);
            assertEquals("Ticket",sheet.getRow(4).getCell(0).getStringCellValue());
            assertEquals("EITMS-1",sheet.getRow(5).getCell(0).getStringCellValue());
            assertNotNull(book.getSheet("Summary"));
        }
    }
    @Test void unauthorizedUserCannotObtainExportScope(){
        var user=new SessionUser(42,7L,"Visitor","v@example.test","Dept");
        assertThrows(SecurityException.class,()->ReportingService.scope(user,new AccessContext(List.of(),List.of()),
                ReportFilter.of(null,null,null,null,null,null,null)));
    }
}
