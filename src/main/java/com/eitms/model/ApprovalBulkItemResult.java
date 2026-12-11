package com.eitms.model;

public final class ApprovalBulkItemResult {
    private final String ticketReference;
    private final String resultStatus;
    private final String message;

    public ApprovalBulkItemResult(String ticketReference, String resultStatus, String message) {
        this.ticketReference = ticketReference;
        this.resultStatus = resultStatus;
        this.message = message;
    }

    public String getTicketReference() {
        return ticketReference;
    }

    public String getResultStatus() {
        return resultStatus;
    }

    public String getMessage() {
        return message;
    }

    public boolean isSuccess() {
        return "APPROVED".equals(resultStatus) || "REJECTED".equals(resultStatus);
    }
}
