package io.github.paco208.ratio.logic;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Holding period rules. The law speaks of "completed" years of holding. A period in years ends on
 * the day with the same date as the purchase, so the lower rate applies from the day after:
 * bought 10 March 2020, sold 10 March 2025 is still 25 %, sold 11 March 2025 is 20 %.
 * (Bought 29 February: the period ends on 28 February in years without that day.)
 */
public final class HoldingPeriod {

    private HoldingPeriod() {
    }

    /** Days from purchase to sale (or to today for open lots). */
    public static long days(LocalDate buyDate, LocalDate date) {
        return ChronoUnit.DAYS.between(buyDate, date);
    }

    /** Tax bracket of a sale on {@code saleDate} of shares bought on {@code buyDate}. */
    public static TaxBracket bracket(LocalDate buyDate, LocalDate saleDate) {
        TaxBracket result = TaxBracket.RATE_25;
        for (TaxBracket b : TaxBracket.values()) {
            if (!saleDate.isBefore(firstDayOf(buyDate, b))) {
                result = b;
            }
        }
        return result;
    }

    /** First day on which a sale falls into the given bracket. */
    public static LocalDate firstDayOf(LocalDate buyDate, TaxBracket bracket) {
        if (bracket.getMinYears() == 0) {
            return buyDate;
        }
        return buyDate.plusYears(bracket.getMinYears()).plusDays(1);
    }

    /** First day with a lower rate than on {@code date}, or null if the rate is already 0 %. */
    public static LocalDate nextBracketDate(LocalDate buyDate, LocalDate date) {
        TaxBracket next = bracket(buyDate, date).next();
        return next == null ? null : firstDayOf(buyDate, next);
    }

    /** Days from {@code date} until the lower rate applies, or -1 if the rate is already 0 %. */
    public static long daysToNextBracket(LocalDate buyDate, LocalDate date) {
        LocalDate next = nextBracketDate(buyDate, date);
        return next == null ? -1 : ChronoUnit.DAYS.between(date, next);
    }
}
