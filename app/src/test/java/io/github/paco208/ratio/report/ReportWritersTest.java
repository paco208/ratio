package io.github.paco208.ratio.report;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;

import io.github.paco208.ratio.archive.ArchivePaths;
import io.github.paco208.ratio.archive.ArchiveStore;
import io.github.paco208.ratio.archive.BackupManager;
import io.github.paco208.ratio.archive.StatementImporter;
import io.github.paco208.ratio.log.ErrorLog;
import io.github.paco208.ratio.logic.FifoCalculator;
import io.github.paco208.ratio.logic.InstrumentResult;
import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.CorporateActionType;
import io.github.paco208.ratio.parser.FlexXml;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Compares reports with prepared expected files in src/test/resources/porocila/. When a report
 * differs, the actual output is written to build/porocila-dejansko/ for comparison.
 */
public class ReportWritersTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private Archive archive;
    private Map<String, InstrumentResult> results;

    @Before
    public void setUp() throws IOException {
        ArchivePaths paths = new ArchivePaths(tmp.newFolder("files").toPath());
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);
        ArchiveStore store = new ArchiveStore(paths.archiveFile(), new BackupManager(paths.backupsDir(), clock, 30));
        StatementImporter importer = new StatementImporter(paths, store, new ErrorLog(paths.errorLog(), clock), clock);
        importer.importStatement(FlexXml.resource("flex_2024.xml"), "flex_2024.xml");
        importer.importStatement(FlexXml.resource("flex_2024h2_2025h1.xml"), "flex_2025.xml");
        archive = store.load();
        results = new FifoCalculator().calculate(archive);
    }

    @Test
    public void yearly2024() throws IOException {
        StringWriter out = new StringWriter();
        new CsvReportWriter().write(archive, results, 2024, out);
        assertMatches("porocilo_2024.csv", out.toString());
    }

    @Test
    public void yearly2025() throws IOException {
        StringWriter out = new StringWriter();
        new CsvReportWriter().write(archive, results, 2025, out);
        assertMatches("porocilo_2025.csv", out.toString());
    }

    @Test
    public void openLots() throws IOException {
        StringWriter out = new StringWriter();
        new HtmlReportWriter().write(archive, results, LocalDate.of(2026, 12, 21), out);
        assertMatches("odprti_loti_2026-12-21.html", out.toString());
    }

    @Test
    public void blockedInstrumentIsShownAsWarning() throws IOException {
        Archive withSplit = new Archive(Archive.CURRENT_FORMAT_VERSION, archive.getInstruments(), archive.getTrades(),
                archive.getCashTransactions(), Collections.singletonList(new CorporateAction("1",
                LocalDate.of(2025, 6, 10), "265598", CorporateActionType.SPLIT, "AAPL <4:1>")), archive.getStatements());
        Map<String, InstrumentResult> r = new FifoCalculator().calculate(withSplit);

        StringWriter csv = new StringWriter();
        new CsvReportWriter().write(withSplit, r, 2024, csv);
        StringWriter html = new StringWriter();
        new HtmlReportWriter().write(withSplit, r, LocalDate.of(2026, 12, 21), html);

        assertTrue(csv.toString().contains("Opozorila\n\"AAPL: Zaznana delitev delnic dne 2025-06-10"));
        assertTrue(html.toString().contains("<li>AAPL: Zaznana delitev delnic dne 2025-06-10"));
        assertTrue(!html.toString().contains("<td>AAPL</td>"));
    }

    @Test
    public void emptyArchive() throws IOException {
        Archive empty = Archive.empty();
        StringWriter html = new StringWriter();
        new HtmlReportWriter().write(empty, new FifoCalculator().calculate(empty), LocalDate.of(2026, 12, 21), html);
        StringWriter csv = new StringWriter();
        new CsvReportWriter().write(empty, new FifoCalculator().calculate(empty), 2026, csv);

        assertTrue(html.toString().contains("Ni odprtih lotov."));
        assertTrue(csv.toString().contains("Skupaj;;;;;0,00;0,00;0,00"));
    }

    @Test
    public void csvFieldsWithSeparatorAreQuoted() {
        assertEquals("a;\"b;c\";\"d \"\"e\"\"\"", CsvReportWriter.join(java.util.Arrays.asList("a", "b;c", "d \"e\"")));
    }

    @Test
    public void numberFormats() {
        assertEquals("1.234.567,89", ReportFormat.eurGrouped(new BigDecimal("1234567.885")));
        assertEquals("-12,35", ReportFormat.eurGrouped(new BigDecimal("-12.345")));
        assertEquals("0,00", ReportFormat.eur(new BigDecimal("0.004")));
        assertEquals("12,5", ReportFormat.number(new BigDecimal("12.500")));
        assertEquals("1000", ReportFormat.number(new BigDecimal("1E+3")));
    }

    @Test
    public void filesAreWrittenToReportsFolder() throws IOException {
        Path dir = tmp.newFolder("porocila").toPath();
        ReportFiles files = new ReportFiles(dir);

        Path csv = files.writeYearly(archive, 2024);
        Path html = files.writeOpenLots(archive, LocalDate.of(2026, 12, 21));

        assertEquals("porocilo_2024.csv", csv.getFileName().toString());
        byte[] bytes = Files.readAllBytes(csv);
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals("odprti_loti_2026-12-21.html", html.getFileName().toString());
        assertEquals(2, new ArrayList<>(java.util.Arrays.asList(dir.toFile().list())).size());
    }

    private static void assertMatches(String expectedName, String actual) throws IOException {
        String expected = new String(FlexXml.class.getResourceAsStream("/porocila/" + expectedName) == null
                ? new byte[0] : readResource("/porocila/" + expectedName), StandardCharsets.UTF_8);
        if (!expected.equals(actual)) {
            Path dir = Paths.get("build", "porocila-dejansko");
            Files.createDirectories(dir);
            Files.write(dir.resolve(expectedName), actual.getBytes(StandardCharsets.UTF_8));
        }
        assertEquals(expected, actual);
    }

    private static byte[] readResource(String name) throws IOException {
        try (java.io.InputStream in = ReportWritersTest.class.getResourceAsStream(name)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        }
    }
}
