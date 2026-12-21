package io.github.paco208.ratio.parser;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import io.github.paco208.ratio.model.CorporateActionType;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class IbkrCsvParserTest {

    private static final String TRADE_HEADER = "\"HEADER\",\"TRNT\",\"CurrencyPrimary\",\"FXRateToBase\",\"AssetClass\","
            + "\"Symbol\",\"Description\",\"Conid\",\"TradeID\",\"DateTime\",\"Quantity\",\"TradePrice\","
            + "\"IBCommission\",\"IBCommissionCurrency\",\"LevelOfDetail\"\n";

    private final IbkrCsvParser parser = new IbkrCsvParser();

    @Test
    public void sameResultAsXml() throws Exception {
        ParsedStatement csv = parser.parse(FlexXml.resource("flex_2024.csv"));
        ParsedStatement xml = new IbkrXmlParser().parse(FlexXml.resource("flex_2024.xml"));

        assertTrue(csv.getErrors().toString(), csv.getErrors().isEmpty());
        assertEquals(xml.getFromDate(), csv.getFromDate());
        assertEquals(xml.getToDate(), csv.getToDate());
        assertEquals(xml.getInstruments(), csv.getInstruments());
        assertEquals(xml.getTrades(), csv.getTrades());
        assertEquals(xml.getCashTransactions(), csv.getCashTransactions());
        assertEquals(xml.getSkippedRows(), csv.getSkippedRows());
        assertEquals(6, csv.getTrades().size());
        assertEquals("VANGUARD FTSE ALL-WORLD UCITS ETF, ACC", csv.getInstruments().get(2).getDescription());
    }

    @Test
    public void quotesCommasAndLineBreaksInFields() throws Exception {
        String desc = "\"Company \"\"Best\"\", Inc.\nSecond line\"";
        ParsedStatement p = parser.parse(csv("EUR", TRADE_HEADER
                + "\"DATA\",\"TRNT\",\"USD\",\"0.9\",\"STK\",\"X\"," + desc + ",\"1\",\"7\",\"20250115;153012\","
                + "\"10\",\"200\",\"-1\",\"USD\",\"EXECUTION\"\n"
                + "\"DATA\",\"TRNT\",\"USD\",\"0.9\",\"STK\",\"X\",\"x\",\"1\",\"8\",\"bad\",\"10\",\"200\",\"-1\",\"USD\",\"EXECUTION\"\n"));

        assertEquals(1, p.getTrades().size());
        assertEquals("Company \"Best\", Inc.\nSecond line", p.getInstruments().get(0).getDescription());
        // The bad row starts on line 10 of the file, after the two-line record on lines 8 and 9.
        assertEquals(Integer.valueOf(10), p.getErrors().get(0).getLine());
    }

    @Test
    public void unquotedFieldsAndCrLfAreAccepted() throws Exception {
        String text = new String(csv("EUR", TRADE_HEADER.replace("\"", "")
                + "DATA,TRNT,USD,0.9,STK,X,x,1,7,20250115;153012,10,200,-1,USD,EXECUTION\n"), StandardCharsets.UTF_8)
                .replace("\n", "\r\n");

        ParsedStatement p = parser.parse(text.getBytes(StandardCharsets.UTF_8));

        assertEquals(1, p.getTrades().size());
        assertTrue(p.getErrors().isEmpty());
    }

    @Test
    public void missingFieldIsReportedWithLine() throws Exception {
        ParsedStatement p = parser.parse(csv("EUR", TRADE_HEADER
                + "\"DATA\",\"TRNT\",\"USD\",\"0.9\",\"STK\",\"X\",\"x\",\"1\",\"\",\"20250115;153012\",\"10\",\"200\","
                + "\"-1\",\"USD\",\"EXECUTION\"\n"));

        assertTrue(p.getTrades().isEmpty());
        assertEquals("Manjka polje tradeID", p.getErrors().get(0).getReason());
        assertEquals(Integer.valueOf(8), p.getErrors().get(0).getLine());
    }

    @Test
    public void shortRowMissesTrailingFields() throws Exception {
        ParsedStatement p = parser.parse(csv("EUR", TRADE_HEADER
                + "\"DATA\",\"TRNT\",\"USD\",\"0.9\",\"STK\",\"X\",\"x\",\"1\",\"7\",\"20250115;153012\",\"10\"\n"));

        assertTrue(p.getTrades().isEmpty());
        assertEquals("Manjka polje tradePrice", p.getErrors().get(0).getReason());
    }

    @Test
    public void nonEurBaseCurrencyImportsNothing() throws Exception {
        ParsedStatement p = parser.parse(csv("CHF", TRADE_HEADER
                + "\"DATA\",\"TRNT\",\"USD\",\"0.9\",\"STK\",\"X\",\"x\",\"1\",\"7\",\"20250115;153012\",\"10\",\"200\","
                + "\"-1\",\"USD\",\"EXECUTION\"\n"));

        assertTrue(p.getTrades().isEmpty());
        assertTrue(p.getErrors().get(0).getReason().contains("CHF"));
    }

    @Test
    public void dataWithoutHeaderIsReportedOnce() throws Exception {
        ParsedStatement p = parser.parse(csv("EUR",
                "\"DATA\",\"TRNT\",\"USD\",\"1\"\n\"DATA\",\"TRNT\",\"USD\",\"2\"\n"));

        assertEquals(1, p.getErrors().size());
        assertTrue(p.getErrors().get(0).getReason().contains("HEADER"));
    }

    @Test
    public void splitsAreRead() throws Exception {
        String section = "\"EOS\",\"TRNT\"\n\"BOS\",\"CORP\",\"Corporate Actions\"\n"
                + "\"HEADER\",\"CORP\",\"AssetClass\",\"Conid\",\"Type\",\"DateTime\",\"TransactionID\",\"Description\"\n"
                + "\"DATA\",\"CORP\",\"STK\",\"265598\",\"FS\",\"20250610;202500\",\"77\",\"AAPL SPLIT 4 FOR 1\"\n";
        ParsedStatement p = parser.parse(csv("EUR", section));

        assertEquals(1, p.getCorporateActions().size());
        assertEquals(CorporateActionType.SPLIT, p.getCorporateActions().get(0).getType());
        assertEquals(LocalDate.of(2025, 6, 10), p.getCorporateActions().get(0).getDate());
    }

    @Test
    public void activityStatementIsRejectedWithExplanation() throws Exception {
        assertRejected(FlexXml.resource("activity_2024.csv"), "To je Activity Statement CSV");
    }

    @Test
    public void csvWithoutSectionCodesIsRejected() {
        assertRejected("ClientAccountID,CurrencyPrimary\nU0000001,EUR\n".getBytes(StandardCharsets.UTF_8),
                "Datoteka ni Flex Query CSV z oznakami sekcij");
    }

    @Test
    public void unclosedQuoteIsRejected() {
        // The last field opens a quote that is never closed.
        assertRejected("\"BOF\",\"U0000001\"\n\"BOA\",\"U0000001\n".getBytes(StandardCharsets.UTF_8),
                "Datoteka ni veljaven CSV");
    }

    @Test
    public void emptyFileIsRejected() {
        assertRejected(" \n".getBytes(StandardCharsets.UTF_8), "Datoteka je prazna");
    }

    /** A one-account statement: lines 1-6 are fixed, the given rows start on line 7. */
    private static byte[] csv(String baseCurrency, String rows) {
        String text = "\"BOF\",\"U0000009\",\"Test\",\"1\",\"20250101\",\"20251231\",\"20260105;083000\"\n"
                + "\"BOA\",\"U0000009\"\n"
                + "\"BOS\",\"ACCT\",\"Account Information\"\n"
                + "\"HEADER\",\"ACCT\",\"ClientAccountID\",\"CurrencyPrimary\"\n"
                + "\"DATA\",\"ACCT\",\"U0000009\",\"" + baseCurrency + "\"\n"
                + "\"BOS\",\"TRNT\",\"Trades\"\n"
                + rows
                + "\"EOA\",\"U0000009\"\n\"EOF\"\n";
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private void assertRejected(byte[] content, String messageStart) {
        try {
            parser.parse(content);
            fail("Expected StatementFormatException");
        } catch (StatementFormatException e) {
            assertTrue(e.getMessage(), e.getMessage().startsWith(messageStart));
        }
    }
}
