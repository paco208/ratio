package io.github.paco208.ratio.archive;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import io.github.paco208.ratio.log.ErrorLog;
import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.ImportedStatement;
import io.github.paco208.ratio.parser.FlexXml;

import static io.github.paco208.ratio.parser.FlexXml.statement;
import static io.github.paco208.ratio.parser.FlexXml.trade;
import static io.github.paco208.ratio.parser.FlexXml.tradeWith;
import static io.github.paco208.ratio.parser.FlexXml.tradeWithout;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class StatementImporterTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private ArchivePaths paths;
    private MutableClock clock;
    private BackupManager backups;
    private ArchiveStore store;
    private ErrorLog errorLog;
    private StatementImporter importer;

    @Before
    public void setUp() throws IOException {
        paths = new ArchivePaths(tmp.newFolder("files").toPath());
        clock = new MutableClock(LocalDateTime.of(2026, 12, 21, 10, 0, 0));
        backups = new BackupManager(paths.backupsDir(), clock, BackupManager.DEFAULT_MAX_BACKUPS);
        store = new ArchiveStore(paths.archiveFile(), backups);
        errorLog = new ErrorLog(paths.errorLog(), clock);
        importer = new StatementImporter(paths, store, errorLog, clock);
    }

    @Test
    public void validStatementIsImported() throws IOException {
        byte[] content = FlexXml.resource("flex_2024.xml");

        ImportResult r = importer.importStatement(content, "flex_2024.xml");

        assertEquals(ImportResult.Status.IMPORTED, r.getStatus());
        assertEquals(6, r.getAddedTrades());
        assertEquals(0, r.getDuplicateTrades());
        assertEquals(5, r.getAddedCashTransactions());
        assertEquals(0, r.getErrors());
        assertNull(r.getFailureReason());

        Archive archive = store.load();
        assertEquals(3, archive.getInstruments().size());
        assertEquals(6, archive.getTrades().size());
        assertEquals(5, archive.getCashTransactions().size());
        ImportedStatement s = archive.getStatements().get(0);
        assertEquals("flex_2024.xml", s.getFileName());
        assertEquals(LocalDate.of(2024, 1, 1), s.getFromDate());
        assertEquals(LocalDate.of(2024, 12, 31), s.getToDate());
        assertEquals(LocalDateTime.of(2026, 12, 21, 10, 0, 0), s.getImportedAt());
        assertEquals(StatementImporter.sha256(content), s.getSha256());
        assertArrayEquals(content, Files.readAllBytes(paths.statementsDir().resolve(s.getSha256())));
        assertTrue(errorLog.readLines().isEmpty());
    }

    @Test
    public void sameFileTwiceAddsNothing() throws IOException {
        byte[] content = FlexXml.resource("flex_2024.xml");
        importer.importStatement(content, "flex_2024.xml");
        byte[] archiveBefore = Files.readAllBytes(paths.archiveFile());
        clock.advance(Duration.ofMinutes(5));

        ImportResult r = importer.importStatement(content, "kopija.xml");

        assertEquals(ImportResult.Status.ALREADY_IMPORTED, r.getStatus());
        assertEquals(0, r.getAddedTrades());
        assertArrayEquals(archiveBefore, Files.readAllBytes(paths.archiveFile()));
        assertTrue(backups.list().isEmpty());
    }

    @Test
    public void sameTradesInDifferentFileAreNotAddedTwice() throws IOException {
        byte[] content = FlexXml.resource("flex_2024.xml");
        importer.importStatement(content, "flex_2024.xml");
        byte[] changedFile = (new String(content, StandardCharsets.UTF_8) + "\n").getBytes(StandardCharsets.UTF_8);

        ImportResult r = importer.importStatement(changedFile, "flex_2024_ponovno.xml");

        assertEquals(ImportResult.Status.IMPORTED, r.getStatus());
        assertEquals(0, r.getAddedTrades());
        assertEquals(6, r.getDuplicateTrades());
        assertEquals(0, r.getAddedCashTransactions());
        assertEquals(5, r.getDuplicateCashTransactions());
        assertEquals(0, r.getErrors());
        Archive archive = store.load();
        assertEquals(6, archive.getTrades().size());
        assertEquals(2, archive.getStatements().size());
    }

    @Test
    public void overlappingStatementsAddOnlyNewRecords() throws IOException {
        importer.importStatement(FlexXml.resource("flex_2024.xml"), "flex_2024.xml");

        ImportResult r = importer.importStatement(FlexXml.resource("flex_2024h2_2025h1.xml"), "flex_2025.xml");

        assertEquals(2, r.getAddedTrades());
        assertEquals(1, r.getDuplicateTrades());
        assertEquals(2, r.getAddedCashTransactions());
        assertEquals(1, r.getDuplicateCashTransactions());
        Archive archive = store.load();
        assertEquals(8, archive.getTrades().size());
        assertEquals(7, archive.getCashTransactions().size());
        assertEquals(3, archive.getInstruments().size());
        // Trades are kept in time order.
        assertEquals("900000101", archive.getTrades().get(0).getIbTradeId());
        assertEquals("900000202", archive.getTrades().get(7).getIbTradeId());
        assertEquals(1, backups.list().size());
    }

    @Test
    public void overlappingStatementsInReverseOrderGiveSameRecords() throws IOException {
        importer.importStatement(FlexXml.resource("flex_2024.xml"), "a.xml");
        importer.importStatement(FlexXml.resource("flex_2024h2_2025h1.xml"), "b.xml");
        Archive forward = store.load();

        StatementImporter other = otherImporter();
        other.importStatement(FlexXml.resource("flex_2024h2_2025h1.xml"), "b.xml");
        other.importStatement(FlexXml.resource("flex_2024.xml"), "a.xml");
        Archive reverse = new ArchiveStore(paths.root().resolve("drugi").resolve("arhiv.json"), backups).load();

        assertEquals(forward.getTrades(), reverse.getTrades());
        assertEquals(forward.getCashTransactions(), reverse.getCashTransactions());
    }

    @Test
    public void changedTradeWithSameIdIsReportedAndOldKept() throws IOException {
        importer.importStatement(statement("EUR", trade("1", ""), ""), "a.xml");

        ImportResult r = importer.importStatement(statement("EUR", tradeWith("1", "tradePrice", "250"), ""), "b.xml");

        assertEquals(0, r.getAddedTrades());
        assertEquals(1, r.getDuplicateTrades());
        assertEquals(1, r.getErrors());
        assertEquals("200", store.load().getTrades().get(0).getPrice().toPlainString());
        List<String> log = errorLog.readLines();
        assertEquals(1, log.size());
        assertTrue(log.get(0), log.get(0).endsWith("\tb.xml\t\tPosel 1 je že v arhivu z drugačnimi podatki; ohranjen je obstoječi"));
    }

    @Test
    public void badRowsAreLoggedAndRestImported() throws IOException {
        ImportResult r = importer.importStatement(statement("EUR",
                trade("1", "") + tradeWithout("2", "conid") + tradeWith("3", "dateTime", "15.1.2025"), ""), "napake.xml");

        assertEquals(ImportResult.Status.IMPORTED, r.getStatus());
        assertEquals(1, r.getAddedTrades());
        assertEquals(2, r.getErrors());
        List<String> log = errorLog.readLines();
        assertEquals(2, log.size());
        assertEquals("2026-12-21T10:00:00\tnapake.xml\t8\tManjka polje conid", log.get(0));
        assertTrue(log.get(1), log.get(1).startsWith("2026-12-21T10:00:00\tnapake.xml\t9\tNapačen datum"));
    }

    @Test
    public void newSplitIsLoggedOnce() throws IOException {
        String action = "<CorporateActions><CorporateAction assetCategory=\"STK\" symbol=\"AAPL\" conid=\"265598\""
                + " type=\"FS\" dateTime=\"20250610;202500\" transactionID=\"77\" /></CorporateActions>";
        byte[] xml = new String(statement("EUR", trade("1", ""), ""), StandardCharsets.UTF_8)
                .replace("</FlexStatement>", action + "</FlexStatement>").getBytes(StandardCharsets.UTF_8);
        byte[] again = (new String(xml, StandardCharsets.UTF_8) + " ").getBytes(StandardCharsets.UTF_8);

        importer.importStatement(xml, "split.xml");
        importer.importStatement(again, "split2.xml");

        assertEquals(1, store.load().getCorporateActions().size());
        List<String> log = errorLog.readLines();
        assertEquals(1, log.size());
        assertTrue(log.get(0), log.get(0).endsWith(
                "\tsplit.xml\t\tZaznana delitev delnic AAPL dne 2025-06-10; loti za ta instrument se ne računajo"));
    }

    @Test
    public void emptyFileFailsAndChangesNothing() throws IOException {
        ImportResult r = importer.importStatement(new byte[0], "prazna.xml");

        assertEquals(ImportResult.Status.FAILED, r.getStatus());
        assertEquals("Datoteka je prazna", r.getFailureReason());
        assertFalse(Files.exists(paths.archiveFile()));
        assertFalse(Files.exists(paths.statementsDir()));
        assertEquals("2026-12-21T10:00:00\tprazna.xml\t\tDatoteka je prazna", errorLog.readLines().get(0));
    }

    @Test
    public void activityStatementFails() throws IOException {
        ImportResult r = importer.importStatement(FlexXml.resource("activity_2024.csv"), "izpisek.csv");

        assertEquals(ImportResult.Status.FAILED, r.getStatus());
        assertTrue(r.getFailureReason().startsWith("To je Activity Statement CSV"));
        assertFalse(Files.exists(paths.archiveFile()));
    }

    @Test
    public void csvAndXmlOfSameStatementGiveSameArchive() throws IOException {
        importer.importStatement(FlexXml.resource("flex_2024.csv"), "flex_2024.csv");

        ImportResult r = importer.importStatement(FlexXml.resource("flex_2024.xml"), "flex_2024.xml");

        assertEquals(ImportResult.Status.IMPORTED, r.getStatus());
        assertEquals(0, r.getAddedTrades());
        assertEquals(6, r.getDuplicateTrades());
        assertEquals(5, r.getDuplicateCashTransactions());
        assertEquals(0, r.getErrors());
    }

    @Test
    public void brokenXmlFailsWithLineInLog() throws IOException {
        ImportResult r = importer.importStatement("<FlexQueryResponse>\n<FlexStatements>\n</FlexQueryResponse>"
                .getBytes(StandardCharsets.UTF_8), "pokvarjen.xml");

        assertEquals(ImportResult.Status.FAILED, r.getStatus());
        String line = errorLog.readLines().get(0);
        assertTrue(line, line.startsWith("2026-12-21T10:00:00\tpokvarjen.xml\t3\tDatoteka ni veljaven XML"));
    }

    @Test
    public void failedFileCanBeImportedAfterArchiveExists() throws IOException {
        importer.importStatement(new byte[0], "prazna.xml");

        ImportResult r = importer.importStatement(FlexXml.resource("flex_2024.xml"), "flex_2024.xml");

        assertEquals(6, r.getAddedTrades());
    }

    @Test
    public void corruptArchiveStopsImport() throws IOException {
        Files.write(paths.archiveFile(), "{ broken".getBytes(StandardCharsets.UTF_8));

        try {
            importer.importStatement(FlexXml.resource("flex_2024.xml"), "flex_2024.xml");
            fail("Expected ArchiveCorruptedException");
        } catch (ArchiveCorruptedException expected) {
            // ok
        }
        assertEquals("{ broken", new String(Files.readAllBytes(paths.archiveFile()), StandardCharsets.UTF_8));
        assertFalse(Files.exists(paths.statementsDir()));
    }

    private StatementImporter otherImporter() throws IOException {
        ArchivePaths otherPaths = new ArchivePaths(paths.root().resolve("drugi"));
        Files.createDirectories(otherPaths.root());
        BackupManager otherBackups = new BackupManager(otherPaths.backupsDir(), clock, 30);
        return new StatementImporter(otherPaths, new ArchiveStore(otherPaths.archiveFile(), otherBackups),
                new ErrorLog(otherPaths.errorLog(), clock), clock);
    }
}
