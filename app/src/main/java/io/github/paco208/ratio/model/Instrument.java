package io.github.paco208.ratio.model;

import java.util.Objects;

/** A traded security, identified by its IBKR contract id (conid). */
public final class Instrument {

    private String conid;
    private String isin;
    private String symbol;
    private String description;
    private String currency;

    private Instrument() {
        // for Gson
    }

    public Instrument(String conid, String isin, String symbol, String description, String currency) {
        this.conid = Objects.requireNonNull(conid, "conid");
        this.isin = isin;
        this.symbol = symbol;
        this.description = description;
        this.currency = currency;
    }

    public String getConid() {
        return conid;
    }

    public String getIsin() {
        return isin;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getDescription() {
        return description;
    }

    public String getCurrency() {
        return currency;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Instrument)) return false;
        Instrument that = (Instrument) o;
        return conid.equals(that.conid)
                && Objects.equals(isin, that.isin)
                && Objects.equals(symbol, that.symbol)
                && Objects.equals(description, that.description)
                && Objects.equals(currency, that.currency);
    }

    @Override
    public int hashCode() {
        return Objects.hash(conid, isin, symbol, description, currency);
    }

    @Override
    public String toString() {
        return symbol + " (" + conid + ")";
    }
}
