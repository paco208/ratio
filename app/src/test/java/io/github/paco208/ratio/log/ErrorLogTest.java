package io.github.paco208.ratio.log;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ErrorLogTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-21T10:30:00.456Z"), ZoneOffset.UTC);

    @Test
    public void missingLogHasNoLines() throws IOException {
        ErrorLog log = new ErrorLog(tmp.getRoot().toPath().resolve("napake.log"), clock);

        assertTrue(log.readLines().isEmpty());
    }

    @Test
    public void linesAreAppendedWithTimeFileLineAndReason() throws IOException {
        Path file = tmp.getRoot().toPath().resolve("files").resolve("napake.log");
        ErrorLog log = new ErrorLog(file, clock);

        log.log("flex_2024.xml", 12, "Manjka tradeID");
        log.log("activity_2024.csv", null, "Osnovna valuta ni EUR");

        List<String> lines = log.readLines();
        assertEquals(2, lines.size());
        assertEquals("2026-12-21T10:30:00\tflex_2024.xml\t12\tManjka tradeID", lines.get(0));
        assertEquals("2026-12-21T10:30:00\tactivity_2024.csv\t\tOsnovna valuta ni EUR", lines.get(1));
    }

    @Test
    public void tabsAndNewlinesInTextStayOnOneLine() throws IOException {
        ErrorLog log = new ErrorLog(tmp.getRoot().toPath().resolve("napake.log"), clock);

        log.log("ime\tdatoteke.xml", 3, "prva vrstica\nnova vrstica\r\n");

        List<String> lines = log.readLines();
        assertEquals(1, lines.size());
        assertEquals(4, lines.get(0).split("\t", -1).length);
    }

    @Test
    public void existingLinesAreKept() throws IOException {
        Path file = tmp.getRoot().toPath().resolve("napake.log");
        new ErrorLog(file, clock).log("a.xml", 1, "prva");

        new ErrorLog(file, clock).log("b.xml", 2, "druga");

        assertEquals(2, new ErrorLog(file, clock).readLines().size());
    }
}
