package io.github.paco208.ratio.logic;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.Lot;
import io.github.paco208.ratio.model.LotClosure;
import io.github.paco208.ratio.model.Trade;

/**
 * Computes lots from the archive's trades: every buy opens a lot, every sale closes the oldest lots
 * first (FIFO). Amounts are converted to EUR with each trade's own rate; the buy commission is part
 * of the cost and the sale commission lowers the proceeds.
 *
 * <p>An instrument is blocked (no lots, a problem instead) if it has a stock split, which is not
 * handled yet, or if a sale is larger than the shares held (short sales are not supported).
 */
public final class FifoCalculator {

    private static final MathContext MC = MathContext.DECIMAL128;

    /** Trades in the order they happened; same time is ordered by trade id. */
    static final Comparator<Trade> TRADE_ORDER = Comparator.comparing(Trade::getDateTime)
            .thenComparing(Trade::getIbTradeId);

    /** @return results per instrument, sorted by conid */
    public Map<String, InstrumentResult> calculate(Archive archive) {
        Map<String, List<Trade>> byInstrument = new TreeMap<>();
        for (Trade t : archive.getTrades()) {
            byInstrument.computeIfAbsent(t.getConid(), k -> new ArrayList<>()).add(t);
        }
        Map<String, CorporateAction> firstSplit = new LinkedHashMap<>();
        for (CorporateAction a : archive.getCorporateActions()) {
            CorporateAction known = firstSplit.get(a.getConid());
            if (known == null || a.getDate().isBefore(known.getDate())) {
                firstSplit.put(a.getConid(), a);
            }
        }

        Map<String, InstrumentResult> results = new LinkedHashMap<>();
        for (Map.Entry<String, List<Trade>> e : byInstrument.entrySet()) {
            String conid = e.getKey();
            CorporateAction split = firstSplit.get(conid);
            if (split != null) {
                results.put(conid, blocked(conid, "Zaznana delitev delnic dne " + split.getDate()
                        + "; loti se ne računajo, dokler delitve niso podprte"));
            } else {
                results.put(conid, calculate(conid, e.getValue()));
            }
        }
        return results;
    }

    private static InstrumentResult calculate(String conid, List<Trade> trades) {
        List<Trade> sorted = new ArrayList<>(trades);
        sorted.sort(TRADE_ORDER);
        List<OpenLot> open = new ArrayList<>();
        List<LotClosure> closures = new ArrayList<>();
        for (Trade t : sorted) {
            if (t.isBuy()) {
                open.add(new OpenLot(t));
                continue;
            }
            BigDecimal toSell = t.getQuantity().negate();
            BigDecimal held = BigDecimal.ZERO;
            for (OpenLot lot : open) {
                held = held.add(lot.remainingQuantity);
            }
            if (held.compareTo(toSell) < 0) {
                return blocked(conid, "Prodaja " + t.getIbTradeId() + " dne " + t.getDateTime().toLocalDate()
                        + " (" + toSell.toPlainString() + ") presega količino v lotih ("
                        + held.toPlainString() + "); prodaja brez kritja ni podprta");
            }
            sell(t, toSell, open, closures);
        }
        List<Lot> openLots = new ArrayList<>();
        for (OpenLot lot : open) {
            openLots.add(lot.toLot());
        }
        return new InstrumentResult(conid, openLots, closures, null);
    }

    private static void sell(Trade sale, BigDecimal toSell, List<OpenLot> open, List<LotClosure> closures) {
        // Proceeds in EUR after the sale commission; split over the closed lots by quantity.
        BigDecimal proceedsLeft = toSell.multiply(sale.getPrice()).add(sale.getCommission())
                .multiply(sale.getFxRateToEur());
        BigDecimal quantityLeft = toSell;
        while (quantityLeft.signum() > 0) {
            OpenLot lot = open.get(0);
            BigDecimal quantity = lot.remainingQuantity.min(quantityLeft);

            BigDecimal cost = lot.remainingQuantity.compareTo(quantity) == 0
                    ? lot.remainingCost
                    : lot.remainingCost.multiply(quantity).divide(lot.remainingQuantity, MC);
            BigDecimal proceeds = quantityLeft.compareTo(quantity) == 0
                    ? proceedsLeft
                    : proceedsLeft.multiply(quantity).divide(quantityLeft, MC);

            lot.remainingQuantity = lot.remainingQuantity.subtract(quantity);
            lot.remainingCost = lot.remainingCost.subtract(cost);
            quantityLeft = quantityLeft.subtract(quantity);
            proceedsLeft = proceedsLeft.subtract(proceeds);

            Lot snapshot = lot.toLot();
            closures.add(new LotClosure(snapshot, sale, quantity, proceeds.subtract(cost),
                    HoldingPeriod.days(lot.buy.getDateTime().toLocalDate(), sale.getDateTime().toLocalDate())));
            if (lot.remainingQuantity.signum() == 0) {
                open.remove(0);
            }
        }
    }

    private static InstrumentResult blocked(String conid, String problem) {
        return new InstrumentResult(conid, new ArrayList<>(), new ArrayList<>(), problem);
    }

    /** Mutable state of a lot while trades are replayed. */
    private static final class OpenLot {
        final Trade buy;
        final BigDecimal cost;
        BigDecimal remainingQuantity;
        BigDecimal remainingCost;

        OpenLot(Trade buy) {
            this.buy = buy;
            // Commission is negative, so subtracting it adds it to the cost.
            this.cost = buy.getQuantity().multiply(buy.getPrice()).subtract(buy.getCommission())
                    .multiply(buy.getFxRateToEur());
            this.remainingQuantity = buy.getQuantity();
            this.remainingCost = cost;
        }

        Lot toLot() {
            return new Lot(buy, buy.getQuantity(), remainingQuantity, cost, remainingCost);
        }
    }
}
