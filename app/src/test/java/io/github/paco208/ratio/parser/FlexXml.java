package io.github.paco208.ratio.parser;

import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Builds small Flex Query statements for tests and reads the test resources. */
public final class FlexXml {

    private FlexXml() {
    }

    /** A statement with one account whose base currency is given (null leaves out AccountInformation). */
    public static byte[] statement(String baseCurrency, String trades, String cash) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<FlexQueryResponse queryName=\"Test\" type=\"AF\">\n");
        xml.append("<FlexStatements count=\"1\">\n");
        xml.append("<FlexStatement accountId=\"U0000009\" fromDate=\"20250101\" toDate=\"20251231\">\n");
        if (baseCurrency != null) {
            xml.append("<AccountInformation accountId=\"U0000009\" currency=\"").append(baseCurrency).append("\" />\n");
        }
        xml.append("<Trades>\n").append(trades).append("</Trades>\n");
        xml.append("<CashTransactions>\n").append(cash).append("</CashTransactions>\n");
        xml.append("</FlexStatement>\n</FlexStatements>\n</FlexQueryResponse>\n");
        return xml.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** A valid USD stock buy with extra attributes appended. */
    public static String trade(String tradeId, String extra) {
        return "<Trade currency=\"USD\" fxRateToBase=\"0.9\" assetCategory=\"STK\" symbol=\"AAPL\""
                + " description=\"APPLE INC\" conid=\"265598\" isin=\"US0378331005\" tradeID=\"" + tradeId + "\""
                + " dateTime=\"20250115;153012\" quantity=\"10\" tradePrice=\"200\" ibCommission=\"-1\""
                + " ibCommissionCurrency=\"USD\" buySell=\"BUY\" levelOfDetail=\"EXECUTION\" " + extra + " />\n";
    }

    /** {@link #trade} with one attribute replaced. */
    public static String tradeWith(String tradeId, String attribute, String value) {
        return trade(tradeId, "").replaceFirst(" " + attribute + "=\"[^\"]*\"", " " + attribute + "=\"" + value + "\"");
    }

    /** {@link #trade} with one attribute left out. */
    public static String tradeWithout(String tradeId, String attribute) {
        return trade(tradeId, "").replaceFirst(" " + attribute + "=\"[^\"]*\"", "");
    }

    public static String cash(String id, String type, String amount) {
        return "<CashTransaction currency=\"USD\" fxRateToBase=\"0.9\" assetCategory=\"STK\" symbol=\"AAPL\""
                + " description=\"test\" conid=\"265598\" dateTime=\"20250516\" amount=\"" + amount + "\""
                + " type=\"" + type + "\" transactionID=\"" + id + "\" />\n";
    }

    public static byte[] resource(String name) throws IOException {
        try (InputStream in = FlexXml.class.getResourceAsStream("/izpiski/" + name)) {
            if (in == null) {
                throw new IOException("Missing test resource " + name);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        }
    }
}
