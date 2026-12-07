package com.eitms.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TicketReferenceTest {
    @Test
    void createsStableYearAndIdBasedReferences() {
        assertEquals("EITMS-2026-00000042", TicketReference.fromId(2026, 42));
    }

    @Test
    void rejectsInvalidReferenceInputs() {
        assertThrows(IllegalArgumentException.class, () -> TicketReference.fromId(1999, 1));
        assertThrows(IllegalArgumentException.class, () -> TicketReference.fromId(2026, 0));
    }
}
