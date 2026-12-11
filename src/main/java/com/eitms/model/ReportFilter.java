package com.eitms.model;
import java.time.LocalDate;
public record ReportFilter(LocalDate startDate,LocalDate endDate,Long departmentId,String priority,
                           Long requestTypeId,String status,String search){
    public static ReportFilter of(String start,String end,String department,String priority,String type,String status,String search){
        try{
            LocalDate from=start==null||start.isBlank()?null:LocalDate.parse(start);
            LocalDate to=end==null||end.isBlank()?null:LocalDate.parse(end);
            if(from!=null&&to!=null&&(to.isBefore(from)||to.isAfter(from.plusYears(5))))throw new IllegalArgumentException("Invalid report date range.");
            Long dep=number(department),req=number(type);String p=priority==null?"":priority.trim().toUpperCase();
            if(!p.isEmpty()&&!p.matches("P[1-4]"))throw new IllegalArgumentException("Invalid priority filter.");
            String s=status==null?"":status.trim().toUpperCase();
            if(!s.isEmpty()&&!java.util.Set.of("DRAFT","SUBMITTED","PENDING_HOD_APPROVAL","APPROVED","REJECTED","ASSIGNED","IN_PROGRESS","ON_HOLD","RESOLVED","PENDING_VERIFICATION","CLOSED","REOPENED").contains(s))throw new IllegalArgumentException("Invalid ticket status.");
            return new ReportFilter(from,to,dep,p.isEmpty()?null:p,req,s.isEmpty()?null:s,search==null?"":search.trim());
        }catch(java.time.format.DateTimeParseException ex){throw new IllegalArgumentException("Dates must use YYYY-MM-DD.",ex);}
    }
    private static Long number(String s){if(s==null||s.isBlank())return null;try{long n=Long.parseLong(s);if(n<=0)throw new IllegalArgumentException("Invalid filter identifier.");return n;}catch(NumberFormatException e){throw new IllegalArgumentException("Invalid filter identifier.",e);}}
}
