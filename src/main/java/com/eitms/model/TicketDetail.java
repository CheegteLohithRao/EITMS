package com.eitms.model;

public final class TicketDetail {
    private final TicketSummary summary;
    private final String requesterName;
    private final String requesterEmail;
    private final String description;
    private final String justification;
    private final String impactSummary;

    public TicketDetail(TicketSummary summary, String requesterName, String requesterEmail,
                        String description, String justification, String impactSummary) {
        this.summary = summary;
        this.requesterName = requesterName;
        this.requesterEmail = requesterEmail;
        this.description = description;
        this.justification = justification;
        this.impactSummary = impactSummary;
    }

    public TicketSummary getSummary() {
        return summary;
    }

    public String getRequesterName() {
        return requesterName;
    }

    public String getRequesterEmail() {
        return requesterEmail;
    }

    public String getDescription() {
        return description;
    }

    public String getJustification() {
        return justification;
    }

    public String getImpactSummary() {
        return impactSummary;
    }
}
