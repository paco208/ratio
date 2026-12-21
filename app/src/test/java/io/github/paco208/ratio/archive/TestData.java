package io.github.paco208.ratio.archive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.CashTransaction;
import io.github.paco208.ratio.model.CashTransactionType;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.CorporateActionType;
import io.github.paco208.ratio.model.ImportedStatement;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Trade;

/** Small fictional archive used by the archive tests. */
final class TestData {

    private TestData() {
    }

    static Archive sampleArchive() {
        Instrument aapl = new Instrument("265598", "US0378331005", "AAPL", "APPLE INC", "USD");
        Instrument vwce = new Instrument("380119451", "IE00BK5BQT80", "VWCE",
                "VANGUARD FTSE ALL-WORLD UCITS ETF, ACC", "EUR");
        Trade buy = new Trade("900000101", LocalDateTime.of(2024, 1, 15, 15, 30, 12), "265598",
                new BigDecimal("10"), new BigDecimal("180.00"), new BigDecimal("-1.00"), "USD",
                new BigDecimal("0.9150"));
        Trade sell = new Trade("900000106", LocalDateTime.of(2024, 8, 20, 15, 45, 0), "265598",
                new BigDecimal("-12"), new BigDecimal("210.00"), new BigDecimal("-1.02"), "USD",
                new BigDecimal("0.9020"));
        // A quantity with many decimals must survive the round trip exactly.
        Trade fractional = new Trade("900000102", LocalDateTime.of(2024, 2, 1, 10, 2, 45), "380119451",
                new BigDecimal("0.123456789012345678"), new BigDecimal("110.00"), new BigDecimal("-1.25"), "EUR",
                BigDecimal.ONE);
        CashTransaction dividend = new CashTransaction("920000101", LocalDate.of(2024, 5, 16), "265598",
                CashTransactionType.DIVIDEND, new BigDecimal("4.50"), "USD", new BigDecimal("0.9270"),
                "AAPL(US0378331005) CASH DIVIDEND USD 0.25 PER SHARE (Ordinary Dividend)");
        CashTransaction interest = new CashTransaction("920000105", LocalDate.of(2024, 12, 3), null,
                CashTransactionType.INTEREST, new BigDecimal("1.12"), "EUR", BigDecimal.ONE,
                "EUR CREDIT INT FOR NOV-2024 – čšž");
        ImportedStatement statement = new ImportedStatement(
                "3f79bb7b435b05321651daefd374cdc681dc06faa65e374e38337b88ca046dea", "flex_2024.xml",
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), LocalDateTime.of(2025, 1, 3, 9, 15, 0));
        return new Archive(Archive.CURRENT_FORMAT_VERSION, Arrays.asList(aapl, vwce),
                Arrays.asList(buy, fractional, sell), Arrays.asList(dividend, interest),
                Collections.singletonList(new CorporateAction("930000001", LocalDate.of(2024, 6, 10), "265598",
                        CorporateActionType.SPLIT, "AAPL SPLIT 4 FOR 1")),
                Collections.singletonList(statement));
    }
}
