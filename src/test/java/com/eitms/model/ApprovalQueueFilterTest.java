package com.eitms.model;

import org.junit.jupiter.api.Test;

import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApprovalQueueFilterTest {
    @Test
    void parsesValidFiltersAndRejectsInvalidOnes() {
        ApprovalQueueFilter filter = ApprovalQueueFilter.from(
                " DEMO-V2 ", " Operations ", "P2", "PENDING", "3", "2026-12-07");

        assertEquals("DEMO-V2", filter.getTicketNumber());
        assertEquals("Operations", filter.getRequester());
        assertEquals("P2", filter.getPriority());
        assertEquals("PENDING", filter.getStatus());
        assertEquals(3L, filter.getRequestTypeId());
        assertEquals("2026-12-07", filter.getSubmittedDate());

        assertThrows(IllegalArgumentException.class,
                () -> ApprovalQueueFilter.from("", "", "P9", "", "", ""));
        assertThrows(IllegalArgumentException.class,
                () -> ApprovalQueueFilter.from("", "", "", "", "", "not-a-date"));
    }

    @Test
    void exposesFilterPropertiesToJspExpressionLanguage() throws Exception {
        Set<String> properties = Arrays.stream(
                        Introspector.getBeanInfo(ApprovalQueueFilter.class).getPropertyDescriptors())
                .map(PropertyDescriptor::getName)
                .collect(Collectors.toSet());

        assertTrue(properties.containsAll(Set.of(
                "ticketNumber", "requester", "priority", "status", "requestTypeId", "submittedDate")));
    }
}
