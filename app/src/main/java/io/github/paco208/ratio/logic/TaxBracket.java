package io.github.paco208.ratio.logic;

import java.math.BigDecimal;

/** Slovenian tax rates on capital gains by holding period (for disposals from 2022 on). */
public enum TaxBracket {
    RATE_25(0, "25"),
    RATE_20(5, "20"),
    RATE_15(10, "15"),
    RATE_0(15, "0");

    private final int minYears;
    private final BigDecimal ratePercent;

    TaxBracket(int minYears, String ratePercent) {
        this.minYears = minYears;
        this.ratePercent = new BigDecimal(ratePercent);
    }

    /** Full years of holding needed for this rate. */
    public int getMinYears() {
        return minYears;
    }

    public BigDecimal getRatePercent() {
        return ratePercent;
    }

    /** The next lower rate, or null for 0 %. */
    public TaxBracket next() {
        TaxBracket[] all = values();
        return ordinal() + 1 < all.length ? all[ordinal() + 1] : null;
    }
}
