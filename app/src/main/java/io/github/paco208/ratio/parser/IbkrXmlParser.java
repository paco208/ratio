package io.github.paco208.ratio.parser;

import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import io.github.paco208.ratio.model.CashTransaction;
import io.github.paco208.ratio.model.CashTransactionType;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.CorporateActionType;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Trade;

/**
 * Reads an IBKR Flex Query statement (XML) with the sections AccountInformation, SecuritiesInfo,
 * Trades, CashTransactions and CorporateActions. SAX is used because it reports line numbers for napake.log and
 * works the same on the JVM and on Android.
 *
 * <p>Rules:
 * <ul>
 *   <li>The base currency of each account (AccountInformation currency) must be EUR, because
 *       fxRateToBase is used as the rate to EUR. Otherwise nothing from that account is imported.</li>
 *   <li>Only stocks and ETFs (assetCategory STK) are imported. Currency conversions (CASH) are
 *       skipped silently, other kinds are skipped and reported.</li>
 *   <li>Only execution rows are imported; order, summary and closed lot rows are skipped.</li>
 * </ul>
 */
public final class IbkrXmlParser {

    static final String EUR = "EUR";
    private static final MathContext DIVISION = MathContext.DECIMAL64;

    /**
     * @throws StatementFormatException if the file is empty, not well-formed XML or not a Flex Query statement
     */
    public ParsedStatement parse(byte[] content) throws StatementFormatException {
        if (content.length == 0 || new String(content, java.nio.charset.StandardCharsets.UTF_8).trim().isEmpty()) {
            throw new StatementFormatException("Datoteka je prazna");
        }
        Handler handler = new Handler();
        try {
            newParser().parse(new InputSource(new ByteArrayInputStream(content)), handler);
        } catch (SAXParseException e) {
            throw new StatementFormatException("Datoteka ni veljaven XML: " + e.getMessage(),
                    e.getLineNumber() > 0 ? e.getLineNumber() : null, e);
        } catch (NotFlexException e) {
            throw new StatementFormatException("Datoteka ni Flex Query izpisek (korenski element je "
                    + e.getMessage() + ")");
        } catch (SAXException | IOException e) {
            throw new StatementFormatException("Datoteke ni mogoče prebrati: " + e.getMessage(), null, e);
        }
        if (!handler.sawStatement) {
            throw new StatementFormatException("V datoteki ni nobenega izpiska (FlexStatement)");
        }
        return handler.result();
    }

    private static SAXParser newParser() throws StatementFormatException {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            // Statements never need a DTD; refusing it blocks external entity tricks.
            trySetFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
            trySetFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
            trySetFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
            return factory.newSAXParser();
        } catch (ParserConfigurationException | SAXException e) {
            throw new StatementFormatException("Bralnika XML ni mogoče pripraviti", null, e);
        }
    }

    private static void trySetFeature(SAXParserFactory factory, String feature, boolean value) {
        try {
            factory.setFeature(feature, value);
        } catch (Exception ignored) {
            // Not every platform parser knows every feature (Android's does not know all of them).
        }
    }

    /** Thrown from the handler when the root element is not FlexQueryResponse. */
    private static final class NotFlexException extends SAXException {
        NotFlexException(String root) {
            super(root);
        }
    }

    /** Thrown for a row that cannot be read; turned into a {@link RowError}. */
    private static final class RowException extends Exception {
        RowException(String message) {
            super(message);
        }
    }

    /** Rows of one FlexStatement, kept until its end so that the base currency is known. */
    private static final class StatementRows {
        final String accountId;
        final int line;
        String baseCurrency;
        final List<Trade> trades = new ArrayList<>();
        final List<CashTransaction> cash = new ArrayList<>();
        final List<CorporateAction> actions = new ArrayList<>();
        final List<RowError> errors = new ArrayList<>();
        final Map<String, Instrument> tradeInstruments = new LinkedHashMap<>();

        StatementRows(String accountId, int line) {
            this.accountId = accountId;
            this.line = line;
        }
    }

    private static final class Handler extends DefaultHandler {

        private Locator locator;
        private boolean rootChecked;
        boolean sawStatement;

        private final List<String> path = new ArrayList<>();
        private StatementRows current;

        private LocalDate fromDate;
        private LocalDate toDate;
        private final Map<String, Instrument> instruments = new LinkedHashMap<>();
        private final List<Trade> trades = new ArrayList<>();
        private final List<CashTransaction> cash = new ArrayList<>();
        private final List<CorporateAction> actions = new ArrayList<>();
        private final List<RowError> errors = new ArrayList<>();
        private int skipped;

        @Override
        public void setDocumentLocator(Locator locator) {
            this.locator = locator;
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) throws SAXException {
            String name = qName;
            if (!rootChecked) {
                rootChecked = true;
                if (!"FlexQueryResponse".equals(name)) {
                    throw new NotFlexException(name);
                }
            }
            String parent = path.isEmpty() ? "" : path.get(path.size() - 1);
            path.add(name);
            switch (name) {
                case "FlexStatement":
                    startStatement(attrs);
                    break;
                case "AccountInformation":
                    if (current != null) {
                        current.baseCurrency = trimToNull(attrs.getValue("currency"));
                    }
                    break;
                case "SecurityInfo":
                    if ("SecuritiesInfo".equals(parent)) {
                        readSecurity(attrs);
                    }
                    break;
                case "Trade":
                    if ("Trades".equals(parent) && current != null) {
                        guarded(() -> readTrade(attrs));
                    }
                    break;
                case "CashTransaction":
                    if ("CashTransactions".equals(parent) && current != null) {
                        guarded(() -> readCash(attrs));
                    }
                    break;
                case "CorporateAction":
                    if ("CorporateActions".equals(parent) && current != null) {
                        guarded(() -> readCorporateAction(attrs));
                    }
                    break;
                default:
                    break;
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            path.remove(path.size() - 1);
            if ("FlexStatement".equals(qName) && current != null) {
                endStatement();
            }
        }

        private void startStatement(Attributes attrs) {
            sawStatement = true;
            current = new StatementRows(trimToNull(attrs.getValue("accountId")), line());
            try {
                String from = attrs.getValue("fromDate");
                if (!IbkrValues.isBlank(from)) {
                    LocalDate d = IbkrValues.parseDate(from);
                    fromDate = fromDate == null || d.isBefore(fromDate) ? d : fromDate;
                }
                String to = attrs.getValue("toDate");
                if (!IbkrValues.isBlank(to)) {
                    LocalDate d = IbkrValues.parseDate(to);
                    toDate = toDate == null || d.isAfter(toDate) ? d : toDate;
                }
            } catch (IllegalArgumentException e) {
                errors.add(new RowError(line(), "Obdobje izpiska: " + e.getMessage()));
            }
        }

        private void endStatement() {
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

        private void readSecurity(Attributes a) {
            String conid = trimToNull(a.getValue("conid"));
            if (conid == null || !"STK".equals(a.getValue("assetCategory"))) {
                return;
            }
            instruments.put(conid, instrumentFrom(a, conid));
        }

        private void readTrade(Attributes a) throws RowException {
            String level = trimToNull(a.getValue("levelOfDetail"));
            if (level != null && !"EXECUTION".equals(level)) {
                skipped++;
                return;
            }
            String category = required(a, "assetCategory");
            if ("CASH".equals(category)) {
                skipped++;
                return;
            }
            String symbol = a.getValue("symbol");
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
        private BigDecimal commission(Attributes a, String currency, BigDecimal fx, String tradeId)
                throws RowException {
            BigDecimal commission = decimal(a, "ibCommission");
            String commissionCurrency = trimToNull(a.getValue("ibCommissionCurrency"));
            if (commissionCurrency == null || commissionCurrency.equals(currency) || commission.signum() == 0) {
                return commission;
            }
            if (EUR.equals(commissionCurrency)) {
                return commission.divide(fx, DIVISION);
            }
            throw new RowException("Posel " + tradeId + " ima provizijo v valuti " + commissionCurrency
                    + ", ki ni valuta posla " + currency + " ne EUR");
        }

        private LocalDateTime tradeDateTime(Attributes a) throws RowException {
            String dateTime = trimToNull(a.getValue("dateTime"));
            String text = dateTime != null ? dateTime : trimToNull(a.getValue("tradeDate"));
            if (text == null) {
                throw new RowException("Manjka polje dateTime");
            }
            try {
                return IbkrValues.parseDateTime(text);
            } catch (IllegalArgumentException e) {
                throw new RowException(capitalize(e.getMessage()));
            }
        }

        private void readCash(Attributes a) throws RowException {
            String level = trimToNull(a.getValue("levelOfDetail"));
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
            String conid = trimToNull(a.getValue("conid"));
            current.cash.add(new CashTransaction(id, date, conid, type, amount, currency, fx,
                    trimToNull(a.getValue("description"))));
        }

        private void readCorporateAction(Attributes a) throws RowException {
            String level = trimToNull(a.getValue("levelOfDetail"));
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
            current.actions.add(new CorporateAction(id, date, conid, type, trimToNull(a.getValue("description"))));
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
                current.errors.add(new RowError(line(), e.getMessage()));
            }
        }

        private static Instrument instrumentFrom(Attributes a, String conid) {
            return new Instrument(conid, trimToNull(a.getValue("isin")), trimToNull(a.getValue("symbol")),
                    trimToNull(a.getValue("description")), trimToNull(a.getValue("currency")));
        }

        private static String required(Attributes a, String field) throws RowException {
            String value = trimToNull(a.getValue(field));
            if (value == null) {
                throw new RowException("Manjka polje " + field);
            }
            return value;
        }

        private static BigDecimal decimal(Attributes a, String field) throws RowException {
            String value = required(a, field);
            try {
                return IbkrValues.parseDecimal(value, field);
            } catch (IllegalArgumentException e) {
                throw new RowException(capitalize(e.getMessage()));
            }
        }

        private static String firstPresent(Attributes a, String... fields) {
            for (String f : fields) {
                String v = trimToNull(a.getValue(f));
                if (v != null) {
                    return v;
                }
            }
            return null;
        }

        private Integer line() {
            return locator == null || locator.getLineNumber() <= 0 ? null : locator.getLineNumber();
        }

        ParsedStatement result() {
            return new ParsedStatement(fromDate, toDate, new ArrayList<>(instruments.values()), trades, cash,
                    actions, errors, skipped);
        }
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
