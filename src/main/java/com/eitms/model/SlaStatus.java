package com.eitms.model;

import java.sql.Timestamp;

public record SlaStatus(long ticketId, Timestamp startAt, Integer targetSeconds,
                        Timestamp originalDeadline, Timestamp effectiveDeadline,
                        Long remainingSeconds, Long elapsedSeconds,
                        Long overdueSeconds, boolean breached,
                        int consumedPercent, String state) {
    public static SlaStatus calculate(long ticketId, Timestamp startAt, Integer targetSeconds,
                                      Timestamp effectiveDeadline, java.time.Instant now) {
        if (startAt == null || targetSeconds == null || effectiveDeadline == null) {
            return new SlaStatus(ticketId, startAt, targetSeconds, effectiveDeadline,
                    effectiveDeadline, null, null, null, false, 0, "NOT_CONFIGURED");
        }
        long elapsed = Math.max(0, now.getEpochSecond()
                - startAt.toInstant().getEpochSecond());
        long remaining = effectiveDeadline.toInstant().getEpochSecond()
                - now.getEpochSecond();
        long overdue = remaining < 0 ? -remaining : 0;
        boolean breached = overdue > 0;
        int consumed = targetSeconds == 0 ? 100
                : (int) Math.min(100,
                (elapsed * 100L) / targetSeconds);
        String state = breached ? "BREACHED"
                : consumed >= 90 ? "CRITICAL"
                : consumed >= 75 ? "WARNING"
                : "HEALTHY";
        Timestamp original = startAt == null
                ? effectiveDeadline
                : Timestamp.from(startAt.toInstant().plusSeconds(targetSeconds));
        return new SlaStatus(ticketId, startAt, targetSeconds, original,
                effectiveDeadline, remaining > 0 ? remaining : 0,
                elapsed, overdue, breached, consumed, state);
    }

    public Timestamp getStartAt() { return startAt; }
    public Integer getTargetSeconds() { return targetSeconds; }
    public Timestamp getOriginalDeadline() { return originalDeadline; }
    public Timestamp getEffectiveDeadline() { return effectiveDeadline; }
    public Long getRemainingSeconds() { return remainingSeconds; }
    public Long getElapsedSeconds() { return elapsedSeconds; }
    public Long getOverdueSeconds() { return overdueSeconds; }
    public boolean isBreached() { return breached; }
    public int getConsumedPercent() { return consumedPercent; }
    public String getState() { return state; }
}
