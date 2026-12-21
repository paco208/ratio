package io.github.paco208.ratio.model;

import java.math.BigDecimal;
import java.util.Objects;

/** The part of a lot closed by one sell trade, computed by the FIFO calculator. Never stored. */
public final class LotClosure {

    private final Lot lot;
    private final Trade sellTrade;
    private final BigDecimal quantity;
    private final BigDecimal gainEur;
    private final long holdingDays;

    public LotClosure(Lot lot, Trade sellTrade, BigDecimal quantity, BigDecimal gainEur, long holdingDays) {
        this.lot = Objects.requireNonNull(lot, "lot");
        this.sellTrade = Objects.requireNonNull(sellTrade, "sellTrade");
        this.quantity = Objects.requireNonNull(quantity, "quantity");
        this.gainEur = Objects.requireNonNull(gainEur, "gainEur");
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

    /** Profit (positive) or loss (negative) in EUR. */
    public BigDecimal getGainEur() {
        return gainEur;
    }

    public long getHoldingDays() {
        return holdingDays;
    }
}
