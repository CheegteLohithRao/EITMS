package com.eitms.model;

import java.util.List;

public final class ApprovalBulkResult {
    private final String decision;
    private final List<ApprovalBulkItemResult> items;
    private final List<Long> batchIds;
    private final String auditWarning;
    private final String returnUrl;

    public ApprovalBulkResult(String decision, List<ApprovalBulkItemResult> items,
                              List<Long> batchIds, String auditWarning, String returnUrl) {
        this.decision = decision;
        this.items = List.copyOf(items);
        this.batchIds = List.copyOf(batchIds);
        this.auditWarning = auditWarning;
        this.returnUrl = returnUrl;
    }

    public String getDecision() {
        return decision;
    }

    public List<ApprovalBulkItemResult> getItems() {
        return items;
    }

    public List<Long> getBatchIds() {
        return batchIds;
    }

    public String getAuditWarning() {
        return auditWarning;
    }

    public String getReturnUrl() {
        return returnUrl;
    }

    public int getSelectedCount() {
        return items.size();
    }

    public long getSucceededCount() {
        return items.stream().filter(ApprovalBulkItemResult::isSuccess).count();
    }

    public long getFailedCount() {
        return getSelectedCount() - getSucceededCount();
    }
}
