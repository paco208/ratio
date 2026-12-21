package io.github.paco208.ratio.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * One executed trade from an IBKR statement. Trades are the source of truth of the archive;
 * lots and reports are always recomputed from them.
 */
public final class Trade {

    private String ibTradeId;
    private LocalDateTime dateTime;
    private String conid;
    /** Positive for a buy, negative for a sell. */
    private BigDecimal quantity;
    private BigDecimal price;
    /** Commission as reported by IBKR, usually negative. */
    private BigDecimal commission;
    private String currency;
    /** Rate that converts an amount in {@link #currency} to EUR. */
    private BigDecimal fxRateToEur;

    private Trade() {
        // for Gson
    }

    public Trade(String ibTradeId, LocalDateTime dateTime, String conid, BigDecimal quantity,
                 BigDecimal price, BigDecimal commission, String currency, BigDecimal fxRateToEur) {
        this.ibTradeId = Objects.requireNonNull(ibTradeId, "ibTradeId");
        this.dateTime = Objects.requireNonNull(dateTime, "dateTime");
        this.conid = Objects.requireNonNull(conid, "conid");
        this.quantity = Objects.requireNonNull(quantity, "quantity");
        this.price = Objects.requireNonNull(price, "price");
        this.commission = Objects.requireNonNull(commission, "commission");
        this.currency = Objects.requireNonNull(currency, "currency");
        this.fxRateToEur = Objects.requireNonNull(fxRateToEur, "fxRateToEur");
    }

    public String getIbTradeId() {
        return ibTradeId;
    }

    public LocalDateTime getDateTime() {
        return dateTime;
    }

    public String getConid() {
        return conid;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getCommission() {
        return commission;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getFxRateToEur() {
        return fxRateToEur;
    }

    public boolean isBuy() {
        return quantity.signum() > 0;
    }

    public boolean isSell() {
        return quantity.signum() < 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Trade)) return false;
        Trade t = (Trade) o;
        return ibTradeId.equals(t.ibTradeId)
                && dateTime.equals(t.dateTime)
                && conid.equals(t.conid)
                && quantity.compareTo(t.quantity) == 0
                && price.compareTo(t.price) == 0
                && commission.compareTo(t.commission) == 0
                && currency.equals(t.currency)
                && fxRateToEur.compareTo(t.fxRateToEur) == 0;
    }

    @Override
    public int hashCode() {
        return ibTradeId.hashCode();
    }

    @Override
    public String toString() {
        return "Trade " + ibTradeId + " " + dateTime + " " + conid + " " + quantity.toPlainString()
                + " @ " + price.toPlainString() + " " + currency;
    }
}
