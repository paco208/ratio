package io.github.paco208.ratio.parser;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.paco208.ratio.model.CashTransaction;
import io.github.paco208.ratio.model.CashTransactionType;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.CorporateActionType;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Trade;

/**
 * Turns Flex Query rows into model objects. Shared by the XML and the CSV parser, so that the same
 * statement gives the same result in both formats. Field names are those of the XML attributes.
 *
 * <p>Rules:
 * <ul>
 *   <li>The base currency of each account (AccountInformation currency) must be EUR, because
 *       fxRateToBase is used as the rate to EUR. Otherwise nothing from that account is imported.</li>
 *   <li>Only stocks and ETFs (assetCategory STK) are imported. Currency conversions (CASH) are
 *       skipped silently, other kinds are skipped and reported.</li>
 *   <li>Only execution rows of trades and detail rows of cash transactions and corporate actions
 *       are imported; order, summary and closed lot rows are skipped.</li>
 *   <li>Of corporate actions only stock splits (FS, RS) are kept.</li>
 * </ul>
 */
final class FlexStatementBuilder {

    static final String EUR = "EUR";
    private static final MathContext DIVISION = MathContext.DECIMAL64;

    /** One row of a section, looked up by XML attribute name. */
    interface FlexRow {
        /** The value, or null if the field is missing. */
        String get(String field);
    }

    /** Thrown for a row that cannot be read; turned into a {@link RowError}. */
    private static final class RowException extends Exception {
        RowException(String message) {
            super(message);
        }
    }

    /** Rows of one account, kept until its end so that the base currency is known. */
    private static final class StatementRows {
        final String accountId;
        final Integer line;
        String baseCurrency;
        final List<Trade> trades = new ArrayList<>();
        final List<CashTransaction> cash = new ArrayList<>();
        final List<CorporateAction> actions = new ArrayList<>();
        final List<RowError> errors = new ArrayList<>();
        final Map<String, Instrument> tradeInstruments = new LinkedHashMap<>();

        StatementRows(String accountId, Integer line) {
            this.accountId = accountId;
            this.line = line;
        }
    }

    private boolean sawStatement;
    private Integer line;
    private StatementRows current;

    private LocalDate fromDate;
    private LocalDate toDate;
    private final Map<String, Instrument> instruments = new LinkedHashMap<>();
    private final List<Trade> trades = new ArrayList<>();
    private final List<CashTransaction> cash = new ArrayList<>();
    private final List<CorporateAction> actions = new ArrayList<>();
    private final List<RowError> errors = new ArrayList<>();
    private int skipped;

    boolean sawStatement() {
        return sawStatement;
    }

    boolean inStatement() {
        return current != null;
    }

    void accountInformation(FlexRow a, Integer line) {
        if (current != null) {
            current.baseCurrency = trimToNull(a.get("currency"));
        }
    }

    void security(FlexRow a, Integer line) {
        readSecurity(a);
    }

    void trade(FlexRow a, Integer line) {
        this.line = line;
        guarded(() -> readTrade(a));
    }

    void cashTransaction(FlexRow a, Integer line) {
        this.line = line;
        guarded(() -> readCash(a));
    }

    void corporateAction(FlexRow a, Integer line) {
        this.line = line;
        guarded(() -> readCorporateAction(a));
    }

    /** A problem with a row that the format parser found itself. */
    void reportError(Integer line, String reason) {
        List<RowError> target = current != null ? current.errors : errors;
        target.add(new RowError(line, reason));
    }

    ParsedStatement result() {
        return new ParsedStatement(fromDate, toDate, new ArrayList<>(instruments.values()), trades, cash,
                actions, errors, skipped);
    }

    private Integer line() {
        return line;
    }

    /** Starts the rows of one account; {@code attrs} holds accountId, fromDate and toDate. */
    void startStatement(FlexRow attrs, Integer line) {
        this.line = line;
        sawStatement = true;
        current = new StatementRows(trimToNull(attrs.get("accountId")), line);
        try {
            String from = attrs.get("fromDate");
            if (!IbkrValues.isBlank(from)) {
                LocalDate d = IbkrValues.parseDate(from);
                fromDate = fromDate == null || d.isBefore(fromDate) ? d : fromDate;
            }
            String to = attrs.get("toDate");
            if (!IbkrValues.isBlank(to)) {
                LocalDate d = IbkrValues.parseDate(to);
                toDate = toDate == null || d.isAfter(toDate) ? d : toDate;
            }
        } catch (IllegalArgumentException e) {
            errors.add(new RowError(line(), "Obdobje izpiska: " + e.getMessage()));
        }
    }

    /** Ends the current account: its rows are kept only if its base currency is EUR. */
    void endStatement() {
        if (current == null) {
            return;
        }
        StatementRows rows = current;
        current = null;
        errors.addAll(rows.errors);
        String account = rows.accountId == null ? "" : " " + rows.accountId;
        if (rows.baseCurrency == null) {
            if (!rows.trades.isEmpty() || !rows.cash.isEmpty() || !rows.actions.isEmpty()) {
                errors.add(new RowError(rows.line, "Osnovna valuta računa" + account
                        + " ni znana (v Flex poizvedbo dodaj sekcijo Account Information); posli niso uvoženi"));
            }
            return;
        }
        if (!EUR.equals(rows.baseCurrency)) {
            errors.add(new RowError(rows.line, "Osnovna valuta računa" + account + " je "
                    + rows.baseCurrency + ", Ratio podpira samo EUR; posli niso uvoženi"));
            return;
        }
        trades.addAll(rows.trades);
        cash.addAll(rows.cash);
        actions.addAll(rows.actions);
        for (Instrument i : rows.tradeInstruments.values()) {
            if (!instruments.containsKey(i.getConid())) {
                instruments.put(i.getConid(), i);
            }
        }
    }

    private void readSecurity(FlexRow a) {
        String conid = trimToNull(a.get("conid"));
        if (conid == null || !"STK".equals(a.get("assetCategory"))) {
            return;
        }
        instruments.put(conid, instrumentFrom(a, conid));
    }

    private void readTrade(FlexRow a) throws RowException {
        requireStatement();
        String level = trimToNull(a.get("levelOfDetail"));
        if (level != null && !"EXECUTION".equals(level)) {
            skipped++;
            return;
        }
        String category = required(a, "assetCategory");
        if ("CASH".equals(category)) {
            skipped++;
            return;
        }
        String symbol = a.get("symbol");
        if (!"STK".equals(category)) {
            throw new RowException("Nepodprta vrsta naložbe " + category
                    + (IbkrValues.isBlank(symbol) ? "" : " (" + symbol.trim() + ")") + "; posel ni uvožen");
        }
        String tradeId = required(a, "tradeID");
        String conid = required(a, "conid");
        String currency = required(a, "currency");
        LocalDateTime dateTime = tradeDateTime(a);
        BigDecimal quantity = decimal(a, "quantity");
        if (quantity.signum() == 0) {
            throw new RowException("Posel " + tradeId + " ima količino 0");
        }
        BigDecimal price = decimal(a, "tradePrice");
        BigDecimal fx = decimal(a, "fxRateToBase");
        if (fx.signum() <= 0) {
            throw new RowException("Posel " + tradeId + " ima neveljaven tečaj fxRateToBase " + fx.toPlainString());
        }
        BigDecimal commission = commission(a, currency, fx, tradeId);
        current.trades.add(new Trade(tradeId, dateTime, conid, quantity, price, commission, currency, fx));
        if (!current.tradeInstruments.containsKey(conid)) {
            current.tradeInstruments.put(conid, instrumentFrom(a, conid));
        }
    }

    /** Commission in the trade currency; a commission charged in EUR is converted back. */
    private BigDecimal commission(FlexRow a, String currency, BigDecimal fx, String tradeId)
            throws RowException {
        BigDecimal commission = decimal(a, "ibCommission");
        String commissionCurrency = trimToNull(a.get("ibCommissionCurrency"));
        if (commissionCurrency == null || commissionCurrency.equals(currency) || commission.signum() == 0) {
            return commission;
        }
        if (EUR.equals(commissionCurrency)) {
            return commission.divide(fx, DIVISION);
        }
        throw new RowException("Posel " + tradeId + " ima provizijo v valuti " + commissionCurrency
                + ", ki ni valuta posla " + currency + " ne EUR");
    }

    private LocalDateTime tradeDateTime(FlexRow a) throws RowException {
        String dateTime = trimToNull(a.get("dateTime"));
        String text = dateTime != null ? dateTime : trimToNull(a.get("tradeDate"));
        if (text == null) {
            throw new RowException("Manjka polje dateTime");
        }
        try {
            return IbkrValues.parseDateTime(text);
        } catch (IllegalArgumentException e) {
            throw new RowException(capitalize(e.getMessage()));
        }
    }

    private void readCash(FlexRow a) throws RowException {
        requireStatement();
        String level = trimToNull(a.get("levelOfDetail"));
        if (level != null && !"DETAIL".equals(level)) {
            skipped++;
            return;
        }
        CashTransactionType type = cashType(required(a, "type"));
        if (type == null) {
            skipped++;
            return;
        }
        String id = required(a, "transactionID");
        String currency = required(a, "currency");
        BigDecimal amount = decimal(a, "amount");
        BigDecimal fx = decimal(a, "fxRateToBase");
        if (fx.signum() <= 0) {
            throw new RowException("Transakcija " + id + " ima neveljaven tečaj fxRateToBase " + fx.toPlainString());
        }
        String dateText = firstPresent(a, "dateTime", "settleDate", "reportDate");
        if (dateText == null) {
            throw new RowException("Manjka polje dateTime");
        }
        LocalDate date;
        try {
            date = IbkrValues.parseDateTime(dateText).toLocalDate();
        } catch (IllegalArgumentException e) {
            throw new RowException(capitalize(e.getMessage()));
        }
        String conid = trimToNull(a.get("conid"));
        current.cash.add(new CashTransaction(id, date, conid, type, amount, currency, fx,
                trimToNull(a.get("description"))));
    }

    private void requireStatement() throws RowException {
        if (current == null) {
            throw new RowException("Vrstica je zunaj izpiska računa");
        }
    }

    private void readCorporateAction(FlexRow a) throws RowException {
        requireStatement();
        String level = trimToNull(a.get("levelOfDetail"));
        if (level != null && !"DETAIL".equals(level)) {
            skipped++;
            return;
        }
        String typeCode = required(a, "type");
        CorporateActionType type;
        if ("FS".equals(typeCode)) {
            type = CorporateActionType.SPLIT;
        } else if ("RS".equals(typeCode)) {
            type = CorporateActionType.REVERSE_SPLIT;
        } else {
            skipped++;
            return;
        }
        String id = firstPresent(a, "transactionID", "actionID");
        if (id == null) {
            throw new RowException("Manjka polje transactionID");
        }
        String conid = required(a, "conid");
        String dateText = firstPresent(a, "dateTime", "reportDate");
        if (dateText == null) {
            throw new RowException("Manjka polje dateTime");
        }
        LocalDate date;
        try {
            date = IbkrValues.parseDateTime(dateText).toLocalDate();
        } catch (IllegalArgumentException e) {
            throw new RowException(capitalize(e.getMessage()));
        }
        current.actions.add(new CorporateAction(id, date, conid, type, trimToNull(a.get("description"))));
    }

    private static CashTransactionType cashType(String type) {
        switch (type) {
            case "Dividends":
                return CashTransactionType.DIVIDEND;
            case "Payment In Lieu Of Dividends":
                return CashTransactionType.PAYMENT_IN_LIEU_OF_DIVIDEND;
            case "Withholding Tax":
                return CashTransactionType.WITHHOLDING_TAX;
            case "Broker Interest Received":
            case "Bond Interest Received":
                return CashTransactionType.INTEREST;
            default:
                // Deposits, withdrawals, fees, interest paid: not part of the archive.
                return null;
        }
    }

    private interface RowReader {
        void read() throws RowException;
    }

    private void guarded(RowReader reader) {
        try {
            reader.read();
        } catch (RowException e) {
            if (current != null) {
            List<RowError> target = current != null ? current.errors : errors;
            target.add(new RowError(line(), e.getMessage()));
        } else {
            errors.add(new RowError(line(), e.getMessage()));
        }
        }
    }

    private static Instrument instrumentFrom(FlexRow a, String conid) {
        return new Instrument(conid, trimToNull(a.get("isin")), trimToNull(a.get("symbol")),
                trimToNull(a.get("description")), trimToNull(a.get("currency")));
    }

    private static String required(FlexRow a, String field) throws RowException {
        String value = trimToNull(a.get(field));
        if (value == null) {
            throw new RowException("Manjka polje " + field);
        }
        return value;
    }

    private static BigDecimal decimal(FlexRow a, String field) throws RowException {
        String value = required(a, field);
        try {
            return IbkrValues.parseDecimal(value, field);
        } catch (IllegalArgumentException e) {
            throw new RowException(capitalize(e.getMessage()));
        }
    }

    private static String firstPresent(FlexRow a, String... fields) {
        for (String f : fields) {
            String v = trimToNull(a.get(f));
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
