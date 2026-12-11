package com.eitms.service;

import com.eitms.dao.PriorityInterruptionDao;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;

class PriorityInterruptionPolicyTest {
    @Test
    void allowsOnlyConfiguredPriorityEscalations() {
        assertTrue(PriorityInterruptionDao.PriorityInterruptionPolicy.allows(true,1,3,1));
        assertTrue(PriorityInterruptionDao.PriorityInterruptionPolicy.allows(true,2,4,2));
        assertFalse(PriorityInterruptionDao.PriorityInterruptionPolicy.allows(true,2,3,2));
        assertFalse(PriorityInterruptionDao.PriorityInterruptionPolicy.allows(true,1,2,2));
        assertFalse(PriorityInterruptionDao.PriorityInterruptionPolicy.allows(false,1,4,1));
        assertFalse(PriorityInterruptionDao.PriorityInterruptionPolicy.allows(true,0,4,1));
    }

    @Test
    void qualifiesInterruptionThroughActualResumptionAndRequiresReasonForLaterResume() {
        Instant start=Instant.parse("2026-12-11T08:00:00Z");
        Instant urgentResolved=Instant.parse("2026-12-11T10:00:00Z");
        Instant resumed=Instant.parse("2026-12-11T13:00:00Z");
        assertEquals(18_000,PriorityInterruptionDao.PriorityInterruptionPolicy
                .qualifyingSeconds(start,resumed));
        assertTrue(PriorityInterruptionDao.PriorityInterruptionPolicy
                .requiresDelayReason(urgentResolved,resumed));
        assertFalse(PriorityInterruptionDao.PriorityInterruptionPolicy
                .requiresDelayReason(urgentResolved,urgentResolved));
    }
}
