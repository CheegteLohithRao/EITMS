package com.eitms.service;

import com.eitms.model.*;
import com.eitms.dao.ReportingDao;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import java.io.ByteArrayOutputStream;
import java.time.*;
import java.util.List;

public final class ReportWorkbook {
    private ReportWorkbook(){}
    public static byte[] create(List<ReportTicket> rows,ReportingDao.ReportData data,ReportFilter filter,Instant generated,String role)throws Exception{
        try(SXSSFWorkbook book=new SXSSFWorkbook(100);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            book.setCompressTempFiles(true);Sheet summary=book.createSheet("Summary");
            String[][] metrics={{"Report",role},{"Generated UTC",generated.toString()},{"Total tickets",Long.toString(data.total())},{"Open",Long.toString(data.open())},{"Pending",Long.toString(data.pending())},{"Resolved",Long.toString(data.resolved())},{"Closed",Long.toString(data.closed())},{"SLA breaches",Long.toString(data.breaches())},{"Overdue open tickets",Long.toString(data.overdue())},{"Pending approvals",Long.toString(data.approvalsPending())},{"Approved decisions",Long.toString(data.approvalsApproved())},{"Rejected decisions",Long.toString(data.approvalsRejected())},{"Interrupted assignments",Long.toString(data.interrupted())},{"Resumed assignments",Long.toString(data.resumed())},{"SLA compliance %",Double.toString(data.compliance())},{"Average resolution seconds",Double.toString(data.averageResolutionSeconds())}};
            for(int r=0;r<metrics.length;r++){Row row=summary.createRow(r);row.createCell(0).setCellValue(metrics[r][0]);row.createCell(1).setCellValue(metrics[r][1]);}summary.setColumnWidth(0,32*256);summary.setColumnWidth(1,30*256);
            writeMapSheet(book,"Department",data.byDepartment());writeMapSheet(book,"Priority",data.byPriority());writeMapSheet(book,"Request Type",data.byRequestType());writeMapSheet(book,"Monthly",data.monthly());writeMapSheet(book,"Workload",data.workload());writeMapSheet(book,"Cross Department",data.crossDepartment());
            Sheet sheet=book.createSheet("Tickets");
            CellStyle head=book.createCellStyle();Font bold=book.createFont();bold.setBold(true);head.setFont(bold);head.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            CellStyle date=book.createCellStyle();date.setDataFormat(book.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss"));
            Row info=sheet.createRow(0);info.createCell(0).setCellValue("EITMS "+role+" report");
            Row filters=sheet.createRow(1);filters.createCell(0).setCellValue("Filters");filters.createCell(1).setCellValue("Start="+(filter.startDate()==null?"All":filter.startDate())+"; End="+(filter.endDate()==null?"All":filter.endDate())+"; Department="+(filter.departmentId()==null?"All authorized":filter.departmentId())+"; Priority="+(filter.priority()==null?"All":filter.priority())+"; Request type="+(filter.requestTypeId()==null?"All":filter.requestTypeId())+"; Status="+(filter.status()==null?"All":filter.status()));
            Row stamp=sheet.createRow(2);stamp.createCell(0).setCellValue("Generated (UTC)");Cell stampCell=stamp.createCell(1);stampCell.setCellValue(java.util.Date.from(generated));stampCell.setCellStyle(date);
            String[] headers={"Ticket","Subject","Requester","Requesting department","Receiving department","Request type","Priority","Status","Submitted at","Closed at","SLA remaining seconds","SLA breached"};
            Row header=sheet.createRow(4);for(int i=0;i<headers.length;i++){Cell c=header.createCell(i);c.setCellValue(headers[i]);c.setCellStyle(head);}
            int row=5;for(ReportTicket t:rows){Row r=sheet.createRow(row++);int i=0;r.createCell(i++).setCellValue(t.ticketNumber());r.createCell(i++).setCellValue(t.subject());r.createCell(i++).setCellValue(t.requester());r.createCell(i++).setCellValue(t.requestingDepartment());r.createCell(i++).setCellValue(t.receivingDepartment());r.createCell(i++).setCellValue(t.requestType());r.createCell(i++).setCellValue(t.priority());r.createCell(i++).setCellValue(t.status());dateCell(r.createCell(i++),t.submittedAt(),date);dateCell(r.createCell(i++),t.closedAt(),date);if(t.slaRemainingSeconds()!=null)r.createCell(i++).setCellValue(t.slaRemainingSeconds());else i++;r.createCell(i).setCellValue(t.slaBreached()?"Yes":"No");}
            sheet.createFreezePane(0,5);sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(4,Math.max(4,row-1),0,headers.length-1));
            int[] widths={18,42,26,24,24,20,12,24,22,22,22,16};for(int i=0;i<widths.length;i++)sheet.setColumnWidth(i,widths[i]*256);
            book.write(out);return out.toByteArray();
        }
    }
    private static void writeMapSheet(Workbook book,String name,List<java.util.Map<String,Object>> data){
        Sheet sheet=book.createSheet(name);Row h=sheet.createRow(0);h.createCell(0).setCellValue("Category");h.createCell(1).setCellValue("Count");
        String extra=!data.isEmpty()&&data.get(0).containsKey("completed")?"Completed":!data.isEmpty()&&data.get(0).containsKey("closed")?"Closed":null;
        if(extra!=null)h.createCell(2).setCellValue(extra);
        int n=1;for(var item:data){Row r=sheet.createRow(n++);Object label=item.get("label"),amount=item.get("amount");r.createCell(0).setCellValue(label==null?"":label.toString());r.createCell(1).setCellValue(amount instanceof Number x?x.doubleValue():0);if(extra!=null){Object val=item.get("completed")!=null?item.get("completed"):item.get("closed");r.createCell(2).setCellValue(val instanceof Number x?x.doubleValue():0);}}
        sheet.setColumnWidth(0,36*256);sheet.setColumnWidth(1,18*256);sheet.setColumnWidth(2,18*256);
    }
    private static void dateCell(Cell c,Instant v,CellStyle style){if(v!=null){c.setCellValue(java.util.Date.from(v));c.setCellStyle(style);}}
}
