package io.github.paco208.ratio.logic;

import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.CorporateActionType;
import io.github.paco208.ratio.model.Lot;
import io.github.paco208.ratio.model.LotClosure;
import io.github.paco208.ratio.model.Trade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FifoCalculatorTest {

    private static final String AAPL = "265598";
    private static final String MSFT = "272093";

    private final FifoCalculator calculator = new FifoCalculator();

    @Test
    public void buyOnlyGivesOneOpenLotWithCommissionInCost() {
        InstrumentResult r = run(buy("1", "2024-01-15T15:30:12", "10", "180", "-1", "0.915")).get(AAPL);

        assertFalse(r.isBlocked());
        assertEquals(1, r.getOpenLots().size());
        Lot lot = r.getOpenLots().get(0);
        assertEquals(0, dec("10").compareTo(lot.getRemainingQuantity()));
        assertEquals(0, dec("1647.915").compareTo(lot.getCostEur()));
        assertEquals(0, dec("1647.915").compareTo(lot.getRemainingCostEur()));
        assertEquals(LocalDate.of(2024, 1, 15), lot.getBuyDate());
        assertTrue(r.getClosures().isEmpty());
    }

    @Test
    public void partialSaleOfOneLot() {
        InstrumentResult r = run(
                buy("1", "2024-01-15T10:00:00", "10", "100", "0", "1"),
                sell("2", "2024-06-01T10:00:00", "4", "150", "0", "1")).get(AAPL);

        assertEquals(1, r.getClosures().size());
        LotClosure c = r.getClosures().get(0);
        assertEquals(0, dec("4").compareTo(c.getQuantity()));
        assertEquals(0, dec("200").compareTo(c.getGainEur()));
        assertEquals(138, c.getHoldingDays());
        Lot open = r.getOpenLots().get(0);
        assertEquals(0, dec("6").compareTo(open.getRemainingQuantity()));
        assertEquals(0, dec("600").compareTo(open.getRemainingCostEur()));
    }

    @Test
    public void twoPartialSalesUseUpLotExactly() {
        InstrumentResult r = run(
                buy("1", "2024-01-15T10:00:00", "3", "100", "-1", "0.9"),
                sell("2", "2024-06-01T10:00:00", "1", "120", "-1", "0.95"),
                sell("3", "2024-07-01T10:00:00", "2", "130", "-1", "0.92")).get(AAPL);

        assertTrue(r.getOpenLots().isEmpty());
        assertEquals(2, r.getClosures().size());
        BigDecimal totalCost = dec("301").multiply(dec("0.9"));
        BigDecimal totalProceeds = dec("119").multiply(dec("0.95")).add(dec("259").multiply(dec("0.92")));
        assertEquals(0, totalProceeds.subtract(totalCost).compareTo(sumGains(r.getClosures())));
    }

    @Test
    public void saleLargerThanOneLotClosesOldestFirst() {
        // The 2024 AAPL trades of flex_2024.xml.
        InstrumentResult r = run(
                buy("900000101", "2024-01-15T15:30:12", "10", "180.00", "-1.00", "0.9150"),
                buy("900000103", "2024-03-04T10:00:00", "5", "185.00", "-1.00", "0.9230"),
                buy("900000104", "2024-03-04T14:00:00", "3", "185.50", "-1.00", "0.9230"),
                sell("900000106", "2024-08-20T15:45:00", "12", "210.00", "-1.02", "0.9020")).get(AAPL);

        List<LotClosure> closures = r.getClosures();
        assertEquals(2, closures.size());
        assertEquals("900000101", closures.get(0).getLot().getBuyTrade().getIbTradeId());
        assertEquals(0, dec("10").compareTo(closures.get(0).getQuantity()));
        assertEquals(218, closures.get(0).getHoldingDays());
        assertEquals("900000103", closures.get(1).getLot().getBuyTrade().getIbTradeId());
        assertEquals(0, dec("2").compareTo(closures.get(1).getQuantity()));
        assertEquals(169, closures.get(1).getHoldingDays());

        BigDecimal proceeds = dec("2518.98").multiply(dec("0.9020"));
        BigDecimal cost = dec("1647.915").add(dec("854.698").multiply(dec("2")).divide(dec("5")));
        assertEquals(0, proceeds.subtract(cost).compareTo(sumGains(closures)));

        assertEquals(2, r.getOpenLots().size());
        assertEquals(0, dec("3").compareTo(r.getOpenLots().get(0).getRemainingQuantity()));
        assertEquals(0, dec("512.8188").compareTo(r.getOpenLots().get(0).getRemainingCostEur()));
        assertEquals(0, dec("3").compareTo(r.getOpenLots().get(1).getRemainingQuantity()));
    }

    @Test
    public void severalBuysOnSameDayAreClosedInTimeOrder() {
        // Listed out of order on purpose: the later buy of the day must stay open.
        InstrumentResult r = run(
                buy("B", "2024-03-04T14:00:00", "3", "120", "0", "1"),
                buy("A", "2024-03-04T10:00:00", "5", "100", "0", "1"),
                sell("S", "2024-05-01T10:00:00", "6", "130", "0", "1")).get(AAPL);

        assertEquals("A", r.getClosures().get(0).getLot().getBuyTrade().getIbTradeId());
        assertEquals(0, dec("5").compareTo(r.getClosures().get(0).getQuantity()));
        assertEquals("B", r.getClosures().get(1).getLot().getBuyTrade().getIbTradeId());
        assertEquals(0, dec("1").compareTo(r.getClosures().get(1).getQuantity()));
        assertEquals(0, dec("2").compareTo(r.getOpenLots().get(0).getRemainingQuantity()));
        assertEquals(0, dec("150").add(dec("10")).compareTo(sumGains(r.getClosures())));
    }

    @Test
    public void buysAtSameTimeAreOrderedByTradeId() {
        InstrumentResult r = run(
                buy("2", "2024-03-04T10:00:00", "1", "200", "0", "1"),
                buy("1", "2024-03-04T10:00:00", "1", "100", "0", "1"),
                sell("3", "2024-05-01T10:00:00", "1", "150", "0", "1")).get(AAPL);

        assertEquals("1", r.getClosures().get(0).getLot().getBuyTrade().getIbTradeId());
    }

    @Test
    public void fractionalShares() {
        InstrumentResult r = run(
                buy("1", "2024-01-15T10:00:00", "0.5", "100", "0", "1"),
                buy("2", "2024-01-16T10:00:00", "0.25", "100", "0", "1"),
                sell("3", "2024-02-01T10:00:00", "0.6", "120", "0", "1")).get(AAPL);

        assertEquals(0, dec("0.15").compareTo(r.getOpenLots().get(0).getRemainingQuantity()));
        assertEquals(0, dec("12").compareTo(sumGains(r.getClosures())));
    }

    @Test
    public void uncoveredSaleBlocksInstrument() {
        Map<String, InstrumentResult> results = run(
                buy("1", "2024-01-15T10:00:00", "5", "100", "0", "1"),
                sell("2", "2024-02-01T10:00:00", "6", "120", "0", "1"),
                buy("3", "2024-01-15T10:00:00", "2", "300", "0", "1", MSFT));

        InstrumentResult aapl = results.get(AAPL);
        assertTrue(aapl.isBlocked());
        assertTrue(aapl.getProblem(), aapl.getProblem().startsWith("Prodaja 2 dne 2024-02-01 (6) presega"));
        assertTrue(aapl.getOpenLots().isEmpty());
        assertTrue(aapl.getClosures().isEmpty());
        assertFalse(results.get(MSFT).isBlocked());
    }

    @Test
    public void saleBeforeAnyBuyIsUncovered() {
        InstrumentResult r = run(
                sell("1", "2024-01-15T10:00:00", "1", "100", "0", "1"),
                buy("2", "2024-01-16T10:00:00", "1", "100", "0", "1")).get(AAPL);

        assertTrue(r.isBlocked());
    }

    @Test
    public void detectedSplitBlocksOnlyThatInstrument() {
        List<Trade> trades = Arrays.asList(
                buy("1", "2024-01-15T10:00:00", "5", "100", "0", "1"),
                sell("2", "2024-08-01T10:00:00", "20", "30", "0", "1"),
                buy("3", "2024-01-15T10:00:00", "2", "300", "0", "1", MSFT));
        CorporateAction split = new CorporateAction("930000001", LocalDate.of(2024, 6, 10), AAPL,
                CorporateActionType.SPLIT, "AAPL SPLIT 4 FOR 1");
        Archive archive = new Archive(Archive.CURRENT_FORMAT_VERSION, new ArrayList<>(), trades, new ArrayList<>(),
                Collections.singletonList(split), new ArrayList<>());

        Map<String, InstrumentResult> results = calculator.calculate(archive);

        assertTrue(results.get(AAPL).isBlocked());
        assertTrue(results.get(AAPL).getProblem().contains("delitev delnic dne 2024-06-10"));
        assertTrue(results.get(AAPL).getOpenLots().isEmpty());
        assertNull(results.get(MSFT).getProblem());
        assertEquals(1, results.get(MSFT).getOpenLots().size());
    }

    @Test
    public void emptyArchiveGivesNoResults() {
        assertTrue(calculator.calculate(Archive.empty()).isEmpty());
    }

    private Map<String, InstrumentResult> run(Trade... trades) {
        Archive archive = new Archive(Archive.CURRENT_FORMAT_VERSION, new ArrayList<>(), Arrays.asList(trades),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        return calculator.calculate(archive);
    }

    private static Trade buy(String id, String time, String qty, String price, String commission, String fx) {
        return buy(id, time, qty, price, commission, fx, AAPL);
    }

    private static Trade buy(String id, String time, String qty, String price, String commission, String fx,
                             String conid) {
        return new Trade(id, LocalDateTime.parse(time), conid, dec(qty), dec(price), dec(commission), "USD", dec(fx));
    }

    private static Trade sell(String id, String time, String qty, String price, String commission, String fx) {
        return new Trade(id, LocalDateTime.parse(time), AAPL, dec(qty).negate(), dec(price), dec(commission), "USD",
                dec(fx));
    }

    private static BigDecimal sumGains(List<LotClosure> closures) {
        BigDecimal sum = BigDecimal.ZERO;
        for (LotClosure c : closures) {
            sum = sum.add(c.getGainEur());
        }
        return sum;
    }

    private static BigDecimal dec(String s) {
        return new BigDecimal(s);
    }
}
