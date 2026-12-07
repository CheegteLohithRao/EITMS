package com.eitms.model;

import org.junit.jupiter.api.Test;

import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

class HodWorkflowBeanPropertiesTest {
    @Test
    void exposesAllHodWorkflowModelPropertiesToJspEl() throws Exception {
        assertHasProperties(HodDashboardStats.class,
                "pendingApprovals", "approvedUnassigned", "assignedInDepartment", "rejected", "criticalAndHigh");
        assertHasProperties(ApprovalQueueItem.class,
                "ticketId", "ticketNumber", "subject", "requesterName", "requestType", "categoryName",
                "classification", "priority", "submittedAt", "currentStatus", "physicalDocumentRequired",
                "physicalGateStatus", "stageId", "stageCode", "stageStatus", "cycleNumber");
        assertHasProperties(ApprovalDecisionRecord.class,
                "cycleNumber", "stageCode", "stageType", "departmentName", "decision",
                "decisionRemark", "approverName", "decidedAt");
        assertHasProperties(AttachmentSummary.class,
                "attachmentId", "originalFilename", "mediaType", "fileSizeBytes", "uploadedByName", "uploadedAt");
        assertHasProperties(EligibleAssignee.class,
                "userId", "fullName", "email", "roleCode", "roleAssignmentId", "ongoingCount", "completedCount");
        assertHasProperties(TicketWorkflowContext.class,
                "receivingDepartmentId", "categoryName", "currentRevisionNumber", "submittedAt",
                "slaTargetSeconds", "slaBaseDeadline", "slaEffectiveDeadline", "requiredHodSignatures",
                "recordedPhysicalSignatures", "currentCycleNumber", "currentCycleStatus",
                "pendingStageId", "pendingStageCode", "pendingStageType", "pendingStageDepartmentName",
                "currentAssigneeName", "assignedByName", "assignedAt", "assignmentReason");
    }

    private static void assertHasProperties(Class<?> type, String... expected) throws Exception {
        Set<String> properties = Arrays.stream(Introspector.getBeanInfo(type).getPropertyDescriptors())
                .map(PropertyDescriptor::getName)
                .collect(Collectors.toSet());
        assertTrue(properties.containsAll(Set.of(expected)),
                () -> "Missing properties on " + type.getSimpleName() + ": " + Set.of(expected));
    }
}
