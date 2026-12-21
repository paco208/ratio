package io.github.paco208.ratio.model;

import java.math.BigDecimal;
import java.util.Objects;

/** The part of a lot closed by one sell trade, computed by the FIFO calculator. Never stored. */
public final class LotClosure {

    private final Lot lot;
    private final Trade sellTrade;
    private final BigDecimal quantity;
    private final BigDecimal costEur;
    private final BigDecimal proceedsEur;
    private final long holdingDays;

    /**
     * @param costEur     part of the lot's cost for the closed quantity, buy commission included
     * @param proceedsEur part of the sale proceeds for the closed quantity, after the sale commission
     */
    public LotClosure(Lot lot, Trade sellTrade, BigDecimal quantity, BigDecimal costEur, BigDecimal proceedsEur,
                      long holdingDays) {
        this.lot = Objects.requireNonNull(lot, "lot");
        this.sellTrade = Objects.requireNonNull(sellTrade, "sellTrade");
        this.quantity = Objects.requireNonNull(quantity, "quantity");
        this.costEur = Objects.requireNonNull(costEur, "costEur");
        this.proceedsEur = Objects.requireNonNull(proceedsEur, "proceedsEur");
        this.holdingDays = holdingDays;
    }

    public Lot getLot() {
        return lot;
    }

    public Trade getSellTrade() {
        return sellTrade;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getCostEur() {
        return costEur;
    }

    public BigDecimal getProceedsEur() {
        return proceedsEur;
    }

    /** Profit (positive) or loss (negative) in EUR. */
    public BigDecimal getGainEur() {
        return proceedsEur.subtract(costEur);
    }

    public long getHoldingDays() {
        return holdingDays;
    }
}
