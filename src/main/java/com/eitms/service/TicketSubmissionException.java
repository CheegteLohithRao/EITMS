package com.eitms.service;

import java.util.Map;

public final class TicketSubmissionException extends Exception {
    private final Map<String, String> fieldErrors;

    public TicketSubmissionException(Map<String, String> fieldErrors) {
        super("The ticket submission contains invalid fields.");
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
