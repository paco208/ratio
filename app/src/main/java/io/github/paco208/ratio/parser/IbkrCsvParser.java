package io.github.paco208.ratio.parser;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Reads an IBKR Flex Query statement in CSV, exported with "Include Section Code and Line
 * Descriptor". Every row starts with a code: BOF/EOF (file), BOA/EOA (account), BOS/EOS
 * (section), HEADER (column names of a section) and DATA. Rows are handed to the same
 * {@link FlexStatementBuilder} as XML rows, so the result is the same as for the XML export.
 *
 * <p>CSV column names are matched to XML attribute names ignoring case and punctuation
 * (TradeID = tradeID, FXRateToBase = fxRateToBase); CurrencyPrimary, AssetClass and
 * ClientAccountID stand for currency, assetCategory and accountId.
 */
public final class IbkrCsvParser {

    private static final Map<String, String> ALIASES = new HashMap<>();
    static {
        ALIASES.put("currencyprimary", "currency");
        ALIASES.put("assetclass", "assetcategory");
        ALIASES.put("clientaccountid", "accountid");
    }

    private enum Section { ACCOUNT, SECURITIES, TRADES, CASH, CORPORATE_ACTIONS, OTHER }

    /**
     * @throws StatementFormatException if the file is empty or not a Flex Query CSV with section codes
     */
    public ParsedStatement parse(byte[] content) throws StatementFormatException {
        String text = new String(content, StandardCharsets.UTF_8);
        if (text.trim().isEmpty()) {
            throw new StatementFormatException("Datoteka je prazna");
        }
        List<CsvReader.Record> records;
        try {
            records = CsvReader.read(text);
        } catch (CsvReader.CsvException e) {
            throw new StatementFormatException("Datoteka ni veljaven CSV: " + e.getMessage(), e.line, e);
        }
        checkKind(records.get(0));

        FlexStatementBuilder builder = new FlexStatementBuilder();
        String fromDate = null;
        String toDate = null;
        Section section = Section.OTHER;
        String sectionCode = null;
        Map<String, List<String>> headers = new HashMap<>();
        Set<String> missingHeaderReported = new HashSet<>();

        for (CsvReader.Record r : records) {
            List<String> f = r.fields;
            String code = f.get(0).trim();
            switch (code) {
                case "BOF":
                    List<String> dates = dates(f);
                    fromDate = dates.size() > 0 ? dates.get(0) : null;
                    toDate = dates.size() > 1 ? dates.get(1) : null;
                    break;
                case "BOA":
                    builder.endStatement();
                    builder.startStatement(statementRow(field(f, 1), fromDate, toDate), r.line);
                    break;
                case "EOA":
                    builder.endStatement();
                    break;
                case "BOS":
                    sectionCode = field(f, 1);
                    section = section(sectionCode, field(f, 2));
                    break;
                case "EOS":
                    section = Section.OTHER;
                    sectionCode = null;
                    break;
                case "HEADER":
                    headers.put(field(f, 1), normalizedNames(f.subList(Math.min(2, f.size()), f.size())));
                    break;
                case "DATA":
                    String rowSection = field(f, 1);
                    Section kind = rowSection != null && rowSection.equals(sectionCode) ? section
                            : section(rowSection, null);
                    if (kind == Section.OTHER) {
                        break;
                    }
                    List<String> names = headers.get(rowSection);
                    if (names == null) {
                        if (missingHeaderReported.add(rowSection)) {
                            builder.reportError(r.line, "Sekcija " + rowSection + " nima vrstice HEADER;"
                                    + " v Flex poizvedbi vključi glave stolpcev");
                        }
                        break;
                    }
                    if (!builder.inStatement()) {
                        builder.startStatement(statementRow(null, fromDate, toDate), r.line);
                    }
                    dispatch(builder, kind, row(names, f.subList(2, f.size())), r.line);
                    break;
                case "EOF":
                    builder.endStatement();
                    break;
                default:
                    builder.reportError(r.line, "Neznana oznaka vrstice »" + code + "«");
                    break;
            }
        }
        builder.endStatement();
        if (!builder.sawStatement()) {
            throw new StatementFormatException("V datoteki ni nobenega izpiska");
        }
        return builder.result();
    }

    private static void checkKind(CsvReader.Record first) throws StatementFormatException {
        String code = first.fields.get(0).trim();
        if (code.equals("BOF") || code.equals("BOA") || code.equals("BOS") || code.equals("HEADER")) {
            return;
        }
        if (code.equals("Statement") && first.fields.size() > 1 && first.fields.get(1).trim().equals("Header")) {
            throw new StatementFormatException("To je Activity Statement CSV; Ratio bere Flex Query"
                    + " (XML ali CSV), ker ima ID poslov in tečaje");
        }
        throw new StatementFormatException("Datoteka ni Flex Query CSV z oznakami sekcij; v Flex poizvedbi"
                + " vključi »Include Section Code and Line Descriptor«", first.line, null);
    }

    private static void dispatch(FlexStatementBuilder builder, Section kind, FlexStatementBuilder.FlexRow row,
                                 int line) {
        switch (kind) {
            case ACCOUNT:
                builder.accountInformation(row, line);
                break;
            case SECURITIES:
                builder.security(row, line);
                break;
            case TRADES:
                builder.trade(row, line);
                break;
            case CASH:
                builder.cashTransaction(row, line);
                break;
            case CORPORATE_ACTIONS:
                builder.corporateAction(row, line);
                break;
            default:
                break;
        }
    }

    /** Section by its code, or by its name in the BOS row if the code is unknown. */
    private static Section section(String code, String name) {
        if (code != null) {
            switch (code) {
                case "ACCT":
                    return Section.ACCOUNT;
                case "SECU":
                    return Section.SECURITIES;
                case "TRNT":
                    return Section.TRADES;
                case "CTRN":
                    return Section.CASH;
                case "CORP":
                    return Section.CORPORATE_ACTIONS;
                default:
                    break;
            }
        }
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (n.startsWith("account information")) {
            return Section.ACCOUNT;
        }
        if (n.startsWith("securities info") || n.startsWith("financial instrument information")) {
            return Section.SECURITIES;
        }
        if (n.startsWith("trades")) {
            return Section.TRADES;
        }
        if (n.startsWith("cash transactions")) {
            return Section.CASH;
        }
        if (n.startsWith("corporate actions")) {
            return Section.CORPORATE_ACTIONS;
        }
        return Section.OTHER;
    }

    private static FlexStatementBuilder.FlexRow statementRow(String accountId, String from, String to) {
        Map<String, String> values = new HashMap<>();
        values.put("accountid", accountId);
        values.put("fromdate", from);
        values.put("todate", to);
        return field -> values.get(normalize(field));
    }

    private static FlexStatementBuilder.FlexRow row(List<String> names, List<String> values) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < names.size() && i < values.size(); i++) {
            map.put(names.get(i), values.get(i));
        }
        return field -> map.get(normalize(field));
    }

    private static List<String> normalizedNames(List<String> names) {
        List<String> result = new ArrayList<>();
        for (String n : names) {
            String key = normalize(n);
            result.add(ALIASES.getOrDefault(key, key));
        }
        return result;
    }

    /** Lower case letters and digits only: "FXRateToBase" and "fxRateToBase" give the same key. */
    static String normalize(String name) {
        StringBuilder b = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                b.append(Character.toLowerCase(c));
            }
        }
        return b.toString();
    }

    /** Values of a BOF row that look like dates (yyyyMMdd or yyyy-MM-dd), in order. */
    private static List<String> dates(List<String> fields) {
        List<String> result = new ArrayList<>();
        for (int i = 1; i < fields.size(); i++) {
            String v = fields.get(i).trim();
            if (v.matches("\\d{8}") || v.matches("\\d{4}-\\d{2}-\\d{2}")) {
                result.add(v);
            }
        }
        return result;
    }

    private static String field(List<String> fields, int index) {
        return index < fields.size() ? fields.get(index).trim() : null;
    }
}
