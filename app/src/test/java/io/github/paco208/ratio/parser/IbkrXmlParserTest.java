package io.github.paco208.ratio.parser;

import org.junit.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

import io.github.paco208.ratio.model.CashTransaction;
import io.github.paco208.ratio.model.CashTransactionType;
import io.github.paco208.ratio.model.CorporateActionType;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Trade;

import static io.github.paco208.ratio.parser.FlexXml.cash;
import static io.github.paco208.ratio.parser.FlexXml.statement;
import static io.github.paco208.ratio.parser.FlexXml.trade;
import static io.github.paco208.ratio.parser.FlexXml.tradeWith;
import static io.github.paco208.ratio.parser.FlexXml.tradeWithout;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class IbkrXmlParserTest {

    private final IbkrXmlParser parser = new IbkrXmlParser();

    @Test
    public void readsValidStatement() throws Exception {
        ParsedStatement p = parser.parse(FlexXml.resource("flex_2024.xml"));

        assertTrue(p.getErrors().toString(), p.getErrors().isEmpty());
        assertEquals(LocalDate.of(2024, 1, 1), p.getFromDate());
        assertEquals(LocalDate.of(2024, 12, 31), p.getToDate());
        assertEquals(3, p.getInstruments().size());
        assertEquals(6, p.getTrades().size());
        assertEquals(5, p.getCashTransactions().size());
        assertEquals(0, p.getSkippedRows());

        Instrument vwce = p.getInstruments().get(2);
        assertEquals("380119451", vwce.getConid());
        assertEquals("IE00BK5BQT80", vwce.getIsin());
        assertEquals("VANGUARD FTSE ALL-WORLD UCITS ETF, ACC", vwce.getDescription());
        assertEquals("EUR", vwce.getCurrency());

        Trade sell = p.getTrades().get(5);
        assertEquals("900000106", sell.getIbTradeId());
        assertEquals(LocalDateTime.of(2024, 8, 20, 15, 45, 0), sell.getDateTime());
        assertEquals("265598", sell.getConid());
        assertEquals(0, new BigDecimal("-12").compareTo(sell.getQuantity()));
        assertEquals(0, new BigDecimal("210").compareTo(sell.getPrice()));
        assertEquals(0, new BigDecimal("-1.02").compareTo(sell.getCommission()));
        assertEquals("USD", sell.getCurrency());
        assertEquals(0, new BigDecimal("0.9020").compareTo(sell.getFxRateToEur()));
        assertTrue(sell.isSell());

        CashTransaction tax = p.getCashTransactions().get(1);
        assertEquals("920000102", tax.getIbTransactionId());
        assertEquals(CashTransactionType.WITHHOLDING_TAX, tax.getType());
        assertEquals(LocalDate.of(2024, 5, 16), tax.getDate());
        assertEquals(0, new BigDecimal("-0.68").compareTo(tax.getAmount()));

        CashTransaction interest = p.getCashTransactions().get(4);
        assertEquals(CashTransactionType.INTEREST, interest.getType());
        assertNull(interest.getConid());
    }

    @Test
    public void missingFieldSkipsOnlyThatRow() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR",
                trade("1", "") + tradeWithout("2", "tradeID") + tradeWithout("3", "ibCommission") + trade("4", ""), ""));

        assertEquals(2, p.getTrades().size());
        assertEquals("1", p.getTrades().get(0).getIbTradeId());
        assertEquals("4", p.getTrades().get(1).getIbTradeId());
        assertEquals(2, p.getErrors().size());
        assertEquals("Manjka polje tradeID", p.getErrors().get(0).getReason());
        assertEquals(Integer.valueOf(8), p.getErrors().get(0).getLine());
        assertEquals("Manjka polje ibCommission", p.getErrors().get(1).getReason());
        assertEquals(Integer.valueOf(9), p.getErrors().get(1).getLine());
    }

    @Test
    public void badDateIsReported() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR",
                tradeWith("1", "dateTime", "2025-13-45;10:00:00") + trade("2", ""), ""));

        assertEquals(1, p.getTrades().size());
        assertEquals(1, p.getErrors().size());
        assertTrue(p.getErrors().get(0).getReason(), p.getErrors().get(0).getReason().startsWith("Napačen datum"));
    }

    @Test
    public void badNumberIsReported() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR", tradeWith("1", "quantity", "1,000"), ""));

        assertTrue(p.getTrades().isEmpty());
        assertTrue(p.getErrors().get(0).getReason().contains("quantity"));
    }

    @Test
    public void zeroQuantityIsReported() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR", tradeWith("1", "quantity", "0"), ""));

        assertTrue(p.getTrades().isEmpty());
        assertEquals(1, p.getErrors().size());
    }

    @Test
    public void isoDatesAreAccepted() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR", tradeWith("1", "dateTime", "2025-01-15;15:30:12"), ""));

        assertEquals(LocalDateTime.of(2025, 1, 15, 15, 30, 12), p.getTrades().get(0).getDateTime());
    }

    @Test
    public void tradeDateIsUsedWithoutDateTime() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR", trade("1", "").replace("dateTime=\"20250115;153012\"",
                "tradeDate=\"20250115\""), ""));

        assertEquals(LocalDateTime.of(2025, 1, 15, 0, 0), p.getTrades().get(0).getDateTime());
    }

    @Test
    public void currencyConversionsAreSkippedSilently() throws Exception {
        String fx = "<Trade currency=\"USD\" fxRateToBase=\"0.9\" assetCategory=\"CASH\" symbol=\"EUR.USD\""
                + " tradeID=\"5\" dateTime=\"20250115;100000\" quantity=\"1000\" tradePrice=\"1.1\""
                + " ibCommission=\"-2\" ibCommissionCurrency=\"EUR\" levelOfDetail=\"EXECUTION\" />\n";
        ParsedStatement p = parser.parse(statement("EUR", fx + trade("1", ""), ""));

        assertEquals(1, p.getTrades().size());
        assertTrue(p.getErrors().isEmpty());
        assertEquals(1, p.getSkippedRows());
    }

    @Test
    public void otherAssetCategoriesAreReported() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR",
                tradeWith("1", "assetCategory", "OPT").replace("symbol=\"AAPL\"", "symbol=\"AAPL 250117C00200000\""),
                ""));

        assertTrue(p.getTrades().isEmpty());
        assertEquals(1, p.getErrors().size());
        assertEquals("Nepodprta vrsta naložbe OPT (AAPL 250117C00200000); posel ni uvožen",
                p.getErrors().get(0).getReason());
    }

    @Test
    public void nonExecutionRowsAreSkipped() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR",
                tradeWith("1", "levelOfDetail", "ORDER") + tradeWith("1", "levelOfDetail", "CLOSED_LOT")
                        + trade("1", ""), ""));

        assertEquals(1, p.getTrades().size());
        assertEquals(2, p.getSkippedRows());
    }

    @Test
    public void commissionInEurIsConvertedToTradeCurrency() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR",
                trade("1", "").replace("ibCommissionCurrency=\"USD\"", "ibCommissionCurrency=\"EUR\"")
                        .replace("ibCommission=\"-1\"", "ibCommission=\"-0.9\""), ""));

        assertEquals(0, new BigDecimal("-1").compareTo(p.getTrades().get(0).getCommission()));
    }

    @Test
    public void commissionInThirdCurrencyIsReported() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR",
                tradeWith("1", "ibCommissionCurrency", "GBP"), ""));

        assertTrue(p.getTrades().isEmpty());
        assertEquals(1, p.getErrors().size());
    }

    @Test
    public void cashTypesAreMappedAndOthersSkipped() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR", "",
                cash("1", "Dividends", "5") + cash("2", "Payment In Lieu Of Dividends", "1")
                        + cash("3", "Withholding Tax", "-0.75") + cash("4", "Deposits/Withdrawals", "1000")
                        + cash("5", "Other Fees", "-10")));

        assertEquals(3, p.getCashTransactions().size());
        assertEquals(CashTransactionType.DIVIDEND, p.getCashTransactions().get(0).getType());
        assertEquals(CashTransactionType.PAYMENT_IN_LIEU_OF_DIVIDEND, p.getCashTransactions().get(1).getType());
        assertEquals(2, p.getSkippedRows());
        assertTrue(p.getErrors().isEmpty());
    }

    @Test
    public void cashWithoutAmountIsReported() throws Exception {
        ParsedStatement p = parser.parse(statement("EUR", "",
                cash("1", "Dividends", "5").replace(" amount=\"5\"", "")));

        assertTrue(p.getCashTransactions().isEmpty());
        assertEquals("Manjka polje amount", p.getErrors().get(0).getReason());
    }

    @Test
    public void splitsAreReadAndOtherCorporateActionsSkipped() throws Exception {
        String actions = "<CorporateActions>\n"
                + "<CorporateAction assetCategory=\"STK\" symbol=\"AAPL\" conid=\"265598\" type=\"FS\""
                + " dateTime=\"20250610;202500\" transactionID=\"77\" description=\"AAPL SPLIT 4 FOR 1\" />\n"
                + "<CorporateAction assetCategory=\"STK\" symbol=\"XYZ\" conid=\"5\" type=\"RS\""
                + " reportDate=\"20250611\" actionID=\"88\" />\n"
                + "<CorporateAction assetCategory=\"STK\" symbol=\"ABC\" conid=\"6\" type=\"TC\""
                + " dateTime=\"20250612\" transactionID=\"99\" />\n"
                + "<CorporateAction assetCategory=\"STK\" symbol=\"DEF\" conid=\"7\" type=\"FS\""
                + " transactionID=\"100\" />\n"
                + "</CorporateActions>\n";
        byte[] xml = new String(statement("EUR", "", ""), StandardCharsets.UTF_8)
                .replace("</FlexStatement>", actions + "</FlexStatement>").getBytes(StandardCharsets.UTF_8);

        ParsedStatement p = parser.parse(xml);

        assertEquals(2, p.getCorporateActions().size());
        assertEquals(CorporateActionType.SPLIT, p.getCorporateActions().get(0).getType());
        assertEquals(LocalDate.of(2025, 6, 10), p.getCorporateActions().get(0).getDate());
        assertEquals("77", p.getCorporateActions().get(0).getIbActionId());
        assertEquals(CorporateActionType.REVERSE_SPLIT, p.getCorporateActions().get(1).getType());
        assertEquals("88", p.getCorporateActions().get(1).getIbActionId());
        assertEquals(1, p.getSkippedRows());
        assertEquals(1, p.getErrors().size());
        assertEquals("Manjka polje dateTime", p.getErrors().get(0).getReason());
    }

    @Test
    public void nonEurBaseCurrencyImportsNothing() throws Exception {
        ParsedStatement p = parser.parse(statement("USD", trade("1", ""), cash("2", "Dividends", "5")));

        assertTrue(p.getTrades().isEmpty());
        assertTrue(p.getCashTransactions().isEmpty());
        assertEquals(1, p.getErrors().size());
        assertTrue(p.getErrors().get(0).getReason().contains("USD"));
    }

    @Test
    public void missingAccountInformationImportsNothing() throws Exception {
        ParsedStatement p = parser.parse(statement(null, trade("1", ""), ""));

        assertTrue(p.getTrades().isEmpty());
        assertEquals(1, p.getErrors().size());
        assertTrue(p.getErrors().get(0).getReason().contains("Account Information"));
    }

    @Test
    public void emptyFileIsRejected() {
        assertRejected(new byte[0], "Datoteka je prazna");
        assertRejected("  \n".getBytes(StandardCharsets.UTF_8), "Datoteka je prazna");
    }

    @Test
    public void brokenXmlIsRejectedWithLine() {
        byte[] content = "<FlexQueryResponse>\n<FlexStatements>\n<FlexStatement\n</FlexQueryResponse>"
                .getBytes(StandardCharsets.UTF_8);
        StatementFormatException e = assertRejected(content, "Datoteka ni veljaven XML");
        assertNotNull(e.getLine());
    }

    @Test
    public void otherXmlIsRejected() {
        assertRejected("<html><body/></html>".getBytes(StandardCharsets.UTF_8), "Datoteka ni Flex Query izpisek");
    }

    @Test
    public void responseWithoutStatementIsRejected() {
        assertRejected("<FlexQueryResponse><FlexStatements count=\"0\"/></FlexQueryResponse>"
                .getBytes(StandardCharsets.UTF_8), "V datoteki ni nobenega izpiska");
    }

    @Test
    public void externalEntitiesAreRejected() throws IOException {
        String xml = "<?xml version=\"1.0\"?>\n<!DOCTYPE r [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>\n"
                + "<FlexQueryResponse><FlexStatements><FlexStatement>&x;</FlexStatement></FlexStatements>"
                + "</FlexQueryResponse>";
        assertRejected(xml.getBytes(StandardCharsets.UTF_8), "Datoteka ni veljaven XML");
    }

    private StatementFormatException assertRejected(byte[] content, String messageStart) {
        try {
            parser.parse(content);
            fail("Expected StatementFormatException");
            return null;
        } catch (StatementFormatException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith(messageStart));
            return e;
        }
    }
}
