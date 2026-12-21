package io.github.paco208.ratio.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * A stock split found in a statement. Until splits are handled (phase 9), lots are not
 * computed for an instrument that has one.
 */
public final class CorporateAction {

    private String ibActionId;
    private LocalDate date;
    private String conid;
    private CorporateActionType type;
    private String description;

    private CorporateAction() {
        // for Gson
    }

    public CorporateAction(String ibActionId, LocalDate date, String conid, CorporateActionType type,
                           String description) {
        this.ibActionId = Objects.requireNonNull(ibActionId, "ibActionId");
        this.date = Objects.requireNonNull(date, "date");
        this.conid = Objects.requireNonNull(conid, "conid");
        this.type = Objects.requireNonNull(type, "type");
        this.description = description;
    }

    public String getIbActionId() {
        return ibActionId;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getConid() {
        return conid;
    }

    public CorporateActionType getType() {
        return type;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CorporateAction)) return false;
        CorporateAction c = (CorporateAction) o;
        return ibActionId.equals(c.ibActionId)
                && date.equals(c.date)
                && conid.equals(c.conid)
                && type == c.type
                && Objects.equals(description, c.description);
    }

    @Override
    public int hashCode() {
        return ibActionId.hashCode();
    }

    @Override
    public String toString() {
        return "CorporateAction " + ibActionId + " " + date + " " + conid + " " + type;
    }
}
