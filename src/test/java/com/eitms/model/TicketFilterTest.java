package com.eitms.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TicketFilterTest {
    @Test
    void exposesFilterPropertiesToJspExpressionLanguage() throws Exception {
        java.util.Set<String> properties = java.util.Arrays.stream(
                        java.beans.Introspector.getBeanInfo(TicketFilter.class).getPropertyDescriptors())
                .map(java.beans.PropertyDescriptor::getName)
                .collect(java.util.stream.Collectors.toSet());

        org.junit.jupiter.api.Assertions.assertTrue(
                properties.containsAll(java.util.Set.of("search", "status", "priority")));
    }
    @Test
    void trimsSearchAndKeepsSupportedFilters() {
        TicketFilter filter = TicketFilter.from("  EITMS-2026  ", "IN_PROGRESS", "P2");

        assertEquals("EITMS-2026", filter.search());
        assertEquals("IN_PROGRESS", filter.status());
        assertEquals("P2", filter.priority());
    }

    @Test
    void rejectsUnsupportedOrOversizedFilters() {
        assertThrows(IllegalArgumentException.class,
                () -> TicketFilter.from("", "UNKNOWN", ""));
        assertThrows(IllegalArgumentException.class,
                () -> TicketFilter.from("x".repeat(101), "", ""));
    }
}
