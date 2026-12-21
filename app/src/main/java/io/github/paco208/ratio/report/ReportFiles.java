package io.github.paco208.ratio.report;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;

import io.github.paco208.ratio.archive.AtomicFiles;
import io.github.paco208.ratio.logic.FifoCalculator;
import io.github.paco208.ratio.logic.InstrumentResult;
import io.github.paco208.ratio.model.Archive;

/** Writes reports to porocila/; lots are always recomputed from the archive. */
public final class ReportFiles {

    /** Byte order mark so that Excel opens the UTF-8 CSV with the right characters. */
    private static final String BOM = "\uFEFF";

    private final Path reportsDir;

    public ReportFiles(Path reportsDir) {
        this.reportsDir = Objects.requireNonNull(reportsDir, "reportsDir");
    }

    /** Writes porocilo_{year}.csv and returns its path. */
    public Path writeYearly(Archive archive, int year) throws IOException {
        Map<String, InstrumentResult> results = new FifoCalculator().calculate(archive);
        StringWriter text = new StringWriter();
        new CsvReportWriter().write(archive, results, year, text);
        Path file = reportsDir.resolve("porocilo_" + year + ".csv");
        AtomicFiles.write(file, (BOM + text).getBytes(StandardCharsets.UTF_8));
        return file;
    }

    /** Writes odprti_loti_{date}.html and returns its path. */
    public Path writeOpenLots(Archive archive, LocalDate asOf) throws IOException {
        Map<String, InstrumentResult> results = new FifoCalculator().calculate(archive);
        StringWriter text = new StringWriter();
        new HtmlReportWriter().write(archive, results, asOf, text);
        Path file = reportsDir.resolve("odprti_loti_" + asOf + ".html");
        AtomicFiles.write(file, text.toString().getBytes(StandardCharsets.UTF_8));
        return file;
    }
}
