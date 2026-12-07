package com.eitms.model;

import java.util.Locale;

public final class TicketReference {
    private TicketReference() {
    }

    public static String fromId(int year, long ticketId) {
        if (year < 2000 || year > 9999 || ticketId <= 0) {
            throw new IllegalArgumentException("A valid year and positive ticket ID are required.");
        }
        return String.format(Locale.ROOT, "EITMS-%04d-%08d", year, ticketId);
    }
}
