package io.github.paco208.ratio.report;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import io.github.paco208.ratio.logic.HoldingPeriod;
import io.github.paco208.ratio.logic.InstrumentResult;
import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.CashTransaction;
import io.github.paco208.ratio.model.CashTransactionType;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.LotClosure;
import io.github.paco208.ratio.model.Trade;

import static io.github.paco208.ratio.report.ReportFormat.eur;
import static io.github.paco208.ratio.report.ReportFormat.number;

/**
 * Yearly report as one CSV file for Excel in Slovenian settings: fields separated by ';', decimal
 * comma, UTF-8. Sections: warnings, trades, closed lots, dividends and taxes, each with a title
 * row, a header row and a blank line after it.
 */
public final class CsvReportWriter {

    private static final char SEP = ';';
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * @param results FIFO results computed from the same archive
     */
    public void write(Archive archive, Map<String, InstrumentResult> results, int year, Writer out)
            throws IOException {
        Map<String, Instrument> instruments = ReportFormat.instrumentsByConid(archive.getInstruments());

        row(out, "Ratio: letno poročilo " + year);
        row(out, "Davčni izračuni so pripomoček, preveri jih glede na navodila FURS.");
        out.write("\n");

        List<String> warnings = new ArrayList<>();
        for (InstrumentResult r : results.values()) {
            if (r.isBlocked()) {
                warnings.add(ReportFormat.symbol(instruments, r.getConid()) + ": " + r.getProblem());
            }
        }
        if (!warnings.isEmpty()) {
            row(out, "Opozorila");
            for (String w : warnings) {
                row(out, w);
            }
            out.write("\n");
        }

        row(out, "Posli");
        row(out, "Datum", "Čas", "Simbol", "ISIN", "Vrsta", "Količina", "Cena", "Valuta", "Provizija",
                "Tečaj v EUR", "Vrednost v EUR", "Provizija v EUR", "ID posla");
        for (Trade t : archive.getTrades()) {
            if (t.getDateTime().getYear() != year) {
                continue;
            }
            BigDecimal value = t.getQuantity().abs().multiply(t.getPrice()).multiply(t.getFxRateToEur());
            BigDecimal commission = t.getCommission().multiply(t.getFxRateToEur());
            row(out, t.getDateTime().toLocalDate().toString(), t.getDateTime().toLocalTime().format(TIME),
                    ReportFormat.symbol(instruments, t.getConid()), ReportFormat.isin(instruments, t.getConid()),
                    ReportFormat.side(t), number(t.getQuantity()), number(t.getPrice()), t.getCurrency(),
                    number(t.getCommission()), number(t.getFxRateToEur()), eur(value), eur(commission),
                    t.getIbTradeId());
        }
        out.write("\n");

        row(out, "Zaprti loti (FIFO)");
        row(out, "Simbol", "ISIN", "Datum nakupa", "Datum prodaje", "Količina", "Nabavna vrednost v EUR",
                "Prodajna vrednost v EUR", "Dobiček/izguba v EUR", "Dni imetništva", "Davčna stopnja %",
                "ID nakupa", "ID prodaje");
        BigDecimal totalCost = BigDecimal.ZERO;
        BigDecimal totalProceeds = BigDecimal.ZERO;
        BigDecimal totalGain = BigDecimal.ZERO;
        for (LotClosure c : closuresInYear(results, year)) {
            String conid = c.getSellTrade().getConid();
            BigDecimal cost = ReportFormat.round(c.getCostEur());
            BigDecimal proceeds = ReportFormat.round(c.getProceedsEur());
            BigDecimal gain = proceeds.subtract(cost);
            totalCost = totalCost.add(cost);
            totalProceeds = totalProceeds.add(proceeds);
            totalGain = totalGain.add(gain);
            row(out, ReportFormat.symbol(instruments, conid), ReportFormat.isin(instruments, conid),
                    c.getLot().getBuyDate().toString(), c.getSellTrade().getDateTime().toLocalDate().toString(),
                    number(c.getQuantity()), eur(cost), eur(proceeds), eur(gain), Long.toString(c.getHoldingDays()),
                    number(HoldingPeriod.bracket(c.getLot().getBuyDate(),
                            c.getSellTrade().getDateTime().toLocalDate()).getRatePercent()),
                    c.getLot().getBuyTrade().getIbTradeId(), c.getSellTrade().getIbTradeId());
        }
        row(out, "Skupaj", "", "", "", "", eur(totalCost), eur(totalProceeds), eur(totalGain));
        out.write("\n");

        row(out, "Dividende, obresti in tuji davek");
        row(out, "Datum", "Simbol", "ISIN", "Vrsta", "Znesek", "Valuta", "Tečaj v EUR", "Znesek v EUR", "Opis",
                "ID transakcije");
        Map<CashTransactionType, BigDecimal> totals = new EnumMap<>(CashTransactionType.class);
        for (CashTransaction c : archive.getCashTransactions()) {
            if (c.getDate().getYear() != year) {
                continue;
            }
            BigDecimal amountEur = ReportFormat.round(c.getAmount().multiply(c.getFxRateToEur()));
            totals.merge(c.getType(), amountEur, BigDecimal::add);
            row(out, c.getDate().toString(), c.getConid() == null ? "" : ReportFormat.symbol(instruments, c.getConid()),
                    ReportFormat.isin(instruments, c.getConid()), ReportFormat.cashType(c.getType()),
                    number(c.getAmount()), c.getCurrency(), number(c.getFxRateToEur()), eur(amountEur),
                    c.getDescription() == null ? "" : c.getDescription(), c.getIbTransactionId());
        }
        for (Map.Entry<CashTransactionType, BigDecimal> e : totals.entrySet()) {
            row(out, "Skupaj", "", "", ReportFormat.cashType(e.getKey()), "", "", "", eur(e.getValue()));
        }
    }

    private static List<LotClosure> closuresInYear(Map<String, InstrumentResult> results, int year) {
        List<LotClosure> list = new ArrayList<>();
        for (InstrumentResult r : results.values()) {
            for (LotClosure c : r.getClosures()) {
                if (c.getSellTrade().getDateTime().getYear() == year) {
                    list.add(c);
                }
            }
        }
        list.sort((a, b) -> {
            int bySale = a.getSellTrade().getDateTime().compareTo(b.getSellTrade().getDateTime());
            return bySale != 0 ? bySale : a.getLot().getBuyTrade().getDateTime()
                    .compareTo(b.getLot().getBuyTrade().getDateTime());
        });
        return list;
    }

    private static void row(Writer out, String... fields) throws IOException {
        out.write(join(Arrays.asList(fields)));
        out.write("\n");
    }

    static String join(List<String> fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                line.append(SEP);
            }
            line.append(escape(fields.get(i)));
        }
        return line.toString();
    }

    /** Quotes a field that contains the separator, a quote or a line break. */
    static String escape(String field) {
        if (field.indexOf(SEP) < 0 && field.indexOf('"') < 0 && field.indexOf('\n') < 0
                && field.indexOf('\r') < 0) {
            return field;
        }
        return '"' + field.replace("\"", "\"\"") + '"';
    }
}
