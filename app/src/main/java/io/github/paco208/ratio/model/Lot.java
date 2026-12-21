package io.github.paco208.ratio.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * An open (or partly closed) purchase, computed from the archive by the FIFO calculator.
 * Never stored.
 */
public final class Lot {

    private final Trade buyTrade;
    private final BigDecimal originalQuantity;
    private final BigDecimal remainingQuantity;
    /** Cost of the whole original quantity in EUR, commission included. */
    private final BigDecimal costEur;
    /** Part of {@link #costEur} that belongs to the remaining quantity. */
    private final BigDecimal remainingCostEur;

    public Lot(Trade buyTrade, BigDecimal originalQuantity, BigDecimal remainingQuantity, BigDecimal costEur,
               BigDecimal remainingCostEur) {
        this.buyTrade = Objects.requireNonNull(buyTrade, "buyTrade");
        this.originalQuantity = Objects.requireNonNull(originalQuantity, "originalQuantity");
        this.remainingQuantity = Objects.requireNonNull(remainingQuantity, "remainingQuantity");
        this.costEur = Objects.requireNonNull(costEur, "costEur");
        this.remainingCostEur = Objects.requireNonNull(remainingCostEur, "remainingCostEur");
    }

    public Trade getBuyTrade() {
        return buyTrade;
    }

    public BigDecimal getOriginalQuantity() {
        return originalQuantity;
    }

    public BigDecimal getRemainingQuantity() {
        return remainingQuantity;
    }

    public BigDecimal getCostEur() {
        return costEur;
    }

    public BigDecimal getRemainingCostEur() {
        return remainingCostEur;
    }

    public LocalDate getBuyDate() {
        return buyTrade.getDateTime().toLocalDate();
    }
}
