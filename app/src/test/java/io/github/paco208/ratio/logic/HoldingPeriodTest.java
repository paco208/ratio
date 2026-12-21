package io.github.paco208.ratio.logic;

import org.junit.Test;

import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class HoldingPeriodTest {

    private static final LocalDate BUY = LocalDate.of(2020, 3, 10);

    @Test
    public void exactlyFiveYearsIsStillTwentyFivePercent() {
        assertEquals(TaxBracket.RATE_25, HoldingPeriod.bracket(BUY, LocalDate.of(2025, 3, 10)));
    }

    @Test
    public void dayAfterFiveYearsIsTwentyPercent() {
        assertEquals(TaxBracket.RATE_20, HoldingPeriod.bracket(BUY, LocalDate.of(2025, 3, 11)));
    }

    @Test
    public void allBracketBoundaries() {
        assertEquals(TaxBracket.RATE_25, HoldingPeriod.bracket(BUY, BUY));
        assertEquals(TaxBracket.RATE_20, HoldingPeriod.bracket(BUY, LocalDate.of(2030, 3, 10)));
        assertEquals(TaxBracket.RATE_15, HoldingPeriod.bracket(BUY, LocalDate.of(2030, 3, 11)));
        assertEquals(TaxBracket.RATE_15, HoldingPeriod.bracket(BUY, LocalDate.of(2035, 3, 10)));
        assertEquals(TaxBracket.RATE_0, HoldingPeriod.bracket(BUY, LocalDate.of(2035, 3, 11)));
        assertEquals(TaxBracket.RATE_0, HoldingPeriod.bracket(BUY, LocalDate.of(2060, 1, 1)));
    }

    @Test
    public void leapDayPurchase() {
        LocalDate leap = LocalDate.of(2024, 2, 29);
        assertEquals(LocalDate.of(2029, 3, 1), HoldingPeriod.firstDayOf(leap, TaxBracket.RATE_20));
        assertEquals(TaxBracket.RATE_25, HoldingPeriod.bracket(leap, LocalDate.of(2029, 2, 28)));
        assertEquals(TaxBracket.RATE_20, HoldingPeriod.bracket(leap, LocalDate.of(2029, 3, 1)));
    }

    @Test
    public void daysToNextBracket() {
        assertEquals(1, HoldingPeriod.daysToNextBracket(BUY, LocalDate.of(2025, 3, 10)));
        assertEquals(LocalDate.of(2025, 3, 11), HoldingPeriod.nextBracketDate(BUY, LocalDate.of(2021, 1, 1)));
        assertEquals(LocalDate.of(2030, 3, 11), HoldingPeriod.nextBracketDate(BUY, LocalDate.of(2025, 3, 11)));
        assertEquals(1827, HoldingPeriod.daysToNextBracket(BUY, BUY));
    }

    @Test
    public void noNextBracketAfterFifteenYears() {
        LocalDate late = LocalDate.of(2040, 1, 1);
        assertNull(HoldingPeriod.nextBracketDate(BUY, late));
        assertEquals(-1, HoldingPeriod.daysToNextBracket(BUY, late));
    }

    @Test
    public void holdingDays() {
        assertEquals(366, HoldingPeriod.days(LocalDate.of(2024, 1, 1), LocalDate.of(2025, 1, 1)));
    }
}
