package io.github.paco208.ratio.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** A dividend, foreign withholding tax or interest payment from an IBKR statement. */
public final class CashTransaction {

    private String ibTransactionId;
    private LocalDate date;
    /** Null for transactions that do not belong to an instrument, such as interest. */
    private String conid;
    private CashTransactionType type;
    /** Positive for income, negative for tax. */
    private BigDecimal amount;
    private String currency;
    private BigDecimal fxRateToEur;
    private String description;

    private CashTransaction() {
        // for Gson
    }

    public CashTransaction(String ibTransactionId, LocalDate date, String conid, CashTransactionType type,
                           BigDecimal amount, String currency, BigDecimal fxRateToEur, String description) {
        this.ibTransactionId = Objects.requireNonNull(ibTransactionId, "ibTransactionId");
        this.date = Objects.requireNonNull(date, "date");
        this.conid = conid;
        this.type = Objects.requireNonNull(type, "type");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.currency = Objects.requireNonNull(currency, "currency");
        this.fxRateToEur = Objects.requireNonNull(fxRateToEur, "fxRateToEur");
        this.description = description;
    }

    public String getIbTransactionId() {
        return ibTransactionId;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getConid() {
        return conid;
    }

    public CashTransactionType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getFxRateToEur() {
        return fxRateToEur;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CashTransaction)) return false;
        CashTransaction c = (CashTransaction) o;
        return ibTransactionId.equals(c.ibTransactionId)
                && date.equals(c.date)
                && Objects.equals(conid, c.conid)
                && type == c.type
                && amount.compareTo(c.amount) == 0
                && currency.equals(c.currency)
                && fxRateToEur.compareTo(c.fxRateToEur) == 0
                && Objects.equals(description, c.description);
    }

    @Override
    public int hashCode() {
        return ibTransactionId.hashCode();
    }

    @Override
    public String toString() {
        return "CashTransaction " + ibTransactionId + " " + date + " " + type + " "
                + amount.toPlainString() + " " + currency;
    }
}
