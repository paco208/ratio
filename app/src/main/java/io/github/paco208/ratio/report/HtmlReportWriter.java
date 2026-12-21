package io.github.paco208.ratio.report;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import io.github.paco208.ratio.logic.HoldingPeriod;
import io.github.paco208.ratio.logic.InstrumentResult;
import io.github.paco208.ratio.logic.TaxBracket;
import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Lot;

/**
 * HTML page with the open lots on a given day and, for each, how many days remain until a sale
 * is taxed at the next lower rate. Lots closest to a lower rate come first.
 */
public final class HtmlReportWriter {

    public void write(Archive archive, Map<String, InstrumentResult> results, LocalDate asOf, Writer out)
            throws IOException {
        Map<String, Instrument> instruments = ReportFormat.instrumentsByConid(archive.getInstruments());

        List<Lot> lots = new ArrayList<>();
        List<InstrumentResult> blocked = new ArrayList<>();
        for (InstrumentResult r : results.values()) {
            lots.addAll(r.getOpenLots());
            if (r.isBlocked()) {
                blocked.add(r);
            }
        }
        lots.sort(Comparator.comparingLong((Lot l) -> sortKey(l, asOf))
                .thenComparing(Lot::getBuyDate)
                .thenComparing(l -> l.getBuyTrade().getIbTradeId()));

        out.write("<!DOCTYPE html>\n<html lang=\"sl\">\n<head>\n<meta charset=\"utf-8\">\n");
        out.write("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n");
        out.write("<title>Ratio: odprti loti na dan " + asOf + "</title>\n");
        out.write("<style>\n"
                + "body{font-family:sans-serif;margin:1em;color:#222}\n"
                + "table{border-collapse:collapse;width:100%}\n"
                + "th,td{border-bottom:1px solid #ccc;padding:.3em .5em;text-align:left}\n"
                + "td.n,th.n{text-align:right}\n"
                + ".opozorilo{background:#fff3cd;padding:.5em}\n"
                + ".opomba{color:#666;font-size:.9em}\n"
                + "</style>\n</head>\n<body>\n");
        out.write("<h1>Odprti loti na dan " + asOf + "</h1>\n");

        if (!blocked.isEmpty()) {
            out.write("<div class=\"opozorilo\">\n<p>Za te instrumente loti niso izračunani:</p>\n<ul>\n");
            for (InstrumentResult r : blocked) {
                out.write("<li>" + escape(ReportFormat.symbol(instruments, r.getConid())) + ": "
                        + escape(r.getProblem()) + "</li>\n");
            }
            out.write("</ul>\n</div>\n");
        }

        if (lots.isEmpty()) {
            out.write("<p>Ni odprtih lotov.</p>\n");
        } else {
            out.write("<table>\n<thead>\n<tr><th>Simbol</th><th>ISIN</th><th>Datum nakupa</th>"
                    + "<th class=\"n\">Količina</th><th class=\"n\">Nabavna vrednost (EUR)</th>"
                    + "<th class=\"n\">Dni imetništva</th><th class=\"n\">Stopnja zdaj</th>"
                    + "<th class=\"n\">Naslednja stopnja</th><th>Od dne</th><th class=\"n\">Še dni</th></tr>\n"
                    + "</thead>\n<tbody>\n");
            BigDecimal totalCost = BigDecimal.ZERO;
            for (Lot lot : lots) {
                String conid = lot.getBuyTrade().getConid();
                TaxBracket now = HoldingPeriod.bracket(lot.getBuyDate(), asOf);
                TaxBracket next = now.next();
                LocalDate nextDate = HoldingPeriod.nextBracketDate(lot.getBuyDate(), asOf);
                totalCost = totalCost.add(ReportFormat.round(lot.getRemainingCostEur()));
                out.write("<tr><td>" + escape(ReportFormat.symbol(instruments, conid)) + "</td>"
                        + "<td>" + escape(ReportFormat.isin(instruments, conid)) + "</td>"
                        + "<td>" + lot.getBuyDate() + "</td>"
                        + "<td class=\"n\">" + ReportFormat.number(lot.getRemainingQuantity()) + "</td>"
                        + "<td class=\"n\">" + ReportFormat.eurGrouped(lot.getRemainingCostEur()) + "</td>"
                        + "<td class=\"n\">" + HoldingPeriod.days(lot.getBuyDate(), asOf) + "</td>"
                        + "<td class=\"n\">" + percent(now) + "</td>"
                        + "<td class=\"n\">" + (next == null ? "" : percent(next)) + "</td>"
                        + "<td>" + (nextDate == null ? "" : nextDate.toString()) + "</td>"
                        + "<td class=\"n\">" + (nextDate == null ? "" : Long.toString(
                                HoldingPeriod.daysToNextBracket(lot.getBuyDate(), asOf))) + "</td></tr>\n");
            }
            out.write("</tbody>\n<tfoot>\n<tr><th colspan=\"4\">Skupaj</th><th class=\"n\">"
                    + ReportFormat.eurGrouped(totalCost) + "</th><th colspan=\"5\"></th></tr>\n</tfoot>\n</table>\n");
        }
        out.write("<p class=\"opomba\">Nižja stopnja velja od dneva po obletnici nakupa. "
                + "Davčni izračuni so pripomoček, preveri jih glede na navodila FURS.</p>\n");
        out.write("</body>\n</html>\n");
    }

    /** Days to the next rate; lots already at 0 % go last. */
    private static long sortKey(Lot lot, LocalDate asOf) {
        long days = HoldingPeriod.daysToNextBracket(lot.getBuyDate(), asOf);
        return days < 0 ? Long.MAX_VALUE : days;
    }

    private static String percent(TaxBracket bracket) {
        return ReportFormat.number(bracket.getRatePercent()) + " %";
    }

    static String escape(String text) {
        StringBuilder b = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '<':
                    b.append("&lt;");
                    break;
                case '>':
                    b.append("&gt;");
                    break;
                case '&':
                    b.append("&amp;");
                    break;
                case '"':
                    b.append("&quot;");
                    break;
                default:
                    b.append(c);
            }
        }
        return b.toString();
    }
}
