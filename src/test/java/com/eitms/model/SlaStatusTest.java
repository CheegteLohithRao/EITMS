package com.eitms.model;

import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlaStatusTest {
    @Test
    void calculatesRemainingElapsedAndConsumedTime() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Instant now = Instant.parse("2026-01-01T01:00:00Z");
        SlaStatus status = SlaStatus.calculate(
                1, Timestamp.from(start), 14400,
                Timestamp.from(start.plusSeconds(14400)), now);
        assertEquals(3600L, status.elapsedSeconds());
        assertEquals(10800L, status.remainingSeconds());
        assertEquals(25, status.consumedPercent());
        assertFalse(status.breached());
    }

    @Test
    void detectsSeventyFiveAndNinetyPercentThresholds() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        SlaStatus warning = SlaStatus.calculate(
                1, Timestamp.from(start), 1000,
                Timestamp.from(start.plusSeconds(1000)),
                start.plusSeconds(750));
        SlaStatus critical = SlaStatus.calculate(
                1, Timestamp.from(start), 1000,
                Timestamp.from(start.plusSeconds(1000)),
                start.plusSeconds(900));
        assertEquals("WARNING", warning.state());
        assertEquals("CRITICAL", critical.state());
    }

    @Test
    void detectsBreachAndOverdueDuration() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        SlaStatus status = SlaStatus.calculate(
                1, Timestamp.from(start), 1000,
                Timestamp.from(start.plusSeconds(1000)),
                start.plusSeconds(1300));
        assertTrue(status.breached());
        assertEquals(300L, status.overdueSeconds());
        assertEquals(0L, status.remainingSeconds());
    }

    @Test
    void originalDeadlineIsNotChangedByEffectiveDeadline() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Timestamp effective = Timestamp.from(start.plusSeconds(1600));
        SlaStatus status = SlaStatus.calculate(
                1, Timestamp.from(start), 1000, effective,
                start.plusSeconds(500));
        assertEquals(Timestamp.from(start.plusSeconds(1000)),
                status.originalDeadline());
        assertEquals(effective, status.effectiveDeadline());
    }
}
