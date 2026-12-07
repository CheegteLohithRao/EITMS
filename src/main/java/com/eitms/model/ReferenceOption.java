package com.eitms.model;

public final class ReferenceOption {
    private final String value;
    private final String label;

    public ReferenceOption(String value, String label) {
        this.value = value;
        this.label = label;
    }

    public String getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }
}
