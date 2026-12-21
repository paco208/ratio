package io.github.paco208.ratio.log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Appends problems found while importing to napake.log, one line per problem:
 * time, file, line number and reason, separated by tabs.
 */
public final class ErrorLog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final Path logFile;
    private final Clock clock;

    public ErrorLog(Path logFile, Clock clock) {
        this.logFile = Objects.requireNonNull(logFile, "logFile");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * @param sourceFile name of the file the problem was found in
     * @param line       line number in that file, or null if unknown
     * @param reason     what is wrong
     */
    public synchronized void log(String sourceFile, Integer line, String reason) throws IOException {
        String time = LocalDateTime.now(clock).format(TIME);
        String entry = time
                + '\t' + clean(sourceFile)
                + '\t' + (line == null ? "" : line.toString())
                + '\t' + clean(reason)
                + '\n';
        Path dir = logFile.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Files.write(logFile, entry.getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE);
    }

    /** All lines of the log, oldest first; empty if there is no log yet. */
    public synchronized List<String> readLines() throws IOException {
        if (!Files.exists(logFile)) {
            return new ArrayList<>();
        }
        return Files.readAllLines(logFile, StandardCharsets.UTF_8);
    }

    /** Keeps one entry on one line with exactly four fields. */
    private static String clean(String text) {
        if (text == null) {
            return "";
        }
        return text.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ');
    }
}
