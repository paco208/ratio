package io.github.paco208.ratio.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.paco208.ratio.model.CashTransactionType;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Trade;

/** Number and label formatting shared by the reports (Slovenian conventions). */
final class ReportFormat {

    private ReportFormat() {
    }

    /** EUR amount rounded to cents, decimal comma, no thousands separator: -1234,50. */
    static String eur(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** EUR amount for reading: 1.234,50. */
    static String eurGrouped(BigDecimal amount) {
        String plain = eur(amount);
        boolean negative = plain.startsWith("-");
        String digits = negative ? plain.substring(1) : plain;
        int comma = digits.indexOf(',');
        String whole = digits.substring(0, comma);
        StringBuilder grouped = new StringBuilder();
        for (int i = 0; i < whole.length(); i++) {
            if (i > 0 && (whole.length() - i) % 3 == 0) {
                grouped.append('.');
            }
            grouped.append(whole.charAt(i));
        }
        return (negative ? "-" : "") + grouped + digits.substring(comma);
    }

    /** Exact number with decimal comma and no trailing zeros: 12,5. */
    static String number(BigDecimal value) {
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0);
        }
        return stripped.toPlainString().replace('.', ',');
    }

    static BigDecimal round(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    static String cashType(CashTransactionType type) {
        switch (type) {
            case DIVIDEND:
                return "dividenda";
            case PAYMENT_IN_LIEU_OF_DIVIDEND:
                return "nadomestilo dividende";
            case WITHHOLDING_TAX:
                return "tuji davek";
            case INTEREST:
                return "obresti";
            default:
                return type.name();
        }
    }

    static String side(Trade trade) {
        return trade.isBuy() ? "nakup" : "prodaja";
    }

    static Map<String, Instrument> instrumentsByConid(List<Instrument> instruments) {
        Map<String, Instrument> map = new HashMap<>();
        for (Instrument i : instruments) {
            map.put(i.getConid(), i);
        }
        return map;
    }

    static String symbol(Map<String, Instrument> instruments, String conid) {
        Instrument i = conid == null ? null : instruments.get(conid);
        return i == null || i.getSymbol() == null ? (conid == null ? "" : conid) : i.getSymbol();
    }

    static String isin(Map<String, Instrument> instruments, String conid) {
        Instrument i = conid == null ? null : instruments.get(conid);
        return i == null || i.getIsin() == null ? "" : i.getIsin();
    }
}
