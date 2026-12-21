package io.github.paco208.ratio.archive;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Dated copies of arhiv.json in varnostne_kopije/. */
public final class BackupManager {

    /** How many backups are kept by default; older ones are deleted. */
    public static final int DEFAULT_MAX_BACKUPS = 30;

    private static final DateTimeFormatter NAME_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss");
    private static final Pattern NAME = Pattern.compile("arhiv_(\\d{4}-\\d{2}-\\d{2}_\\d{6})(?:_(\\d+))?\\.json");

    private final Path backupsDir;
    private final Clock clock;
    private final int maxBackups;

    /**
     * @param maxBackups how many backups to keep; 0 or less keeps all of them
     */
    public BackupManager(Path backupsDir, Clock clock, int maxBackups) {
        this.backupsDir = Objects.requireNonNull(backupsDir, "backupsDir");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.maxBackups = maxBackups;
    }

    /**
     * Copies the archive to a new dated backup, then deletes the oldest backups over the limit.
     *
     * @return the new backup file
     */
    public Path backup(Path archiveFile) throws IOException {
        byte[] content = Files.readAllBytes(archiveFile);
        Files.createDirectories(backupsDir);
        String stamp = LocalDateTime.now(clock).format(NAME_TIME);
        Path target = backupsDir.resolve("arhiv_" + stamp + ".json");
        for (int n = 2; Files.exists(target); n++) {
            target = backupsDir.resolve("arhiv_" + stamp + "_" + n + ".json");
        }
        AtomicFiles.write(target, content);
        prune();
        return target;
    }

    /** Backups, newest first. */
    public List<Path> list() throws IOException {
        List<Path> result = new ArrayList<>();
        if (!Files.isDirectory(backupsDir)) {
            return result;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(backupsDir)) {
            for (Path file : files) {
                if (NAME.matcher(file.getFileName().toString()).matches()) {
                    result.add(file);
                }
            }
        }
        result.sort(Comparator.comparing(BackupManager::stamp)
                .thenComparingInt(BackupManager::sequence)
                .reversed());
        return result;
    }

    /** Time a backup was made, taken from its file name. */
    public static LocalDateTime backupTime(Path backup) {
        return LocalDateTime.parse(stamp(backup), NAME_TIME);
    }

    /**
     * Replaces the archive with the given backup. The current archive, if any, is backed up first,
     * so a restore can itself be undone.
     */
    public void restore(Path backup, Path archiveFile) throws IOException {
        // Read first: backing up the current archive may prune the backup being restored.
        byte[] content = Files.readAllBytes(backup);
        if (Files.exists(archiveFile)) {
            backup(archiveFile);
        }
        AtomicFiles.write(archiveFile, content);
    }

    private void prune() throws IOException {
        if (maxBackups <= 0) {
            return;
        }
        List<Path> backups = list();
        for (int i = maxBackups; i < backups.size(); i++) {
            Files.deleteIfExists(backups.get(i));
        }
    }

    private static String stamp(Path backup) {
        return matcher(backup).group(1);
    }

    private static int sequence(Path backup) {
        String n = matcher(backup).group(2);
        return n == null ? 1 : Integer.parseInt(n);
    }

    private static Matcher matcher(Path backup) {
        Matcher m = NAME.matcher(backup.getFileName().toString());
        if (!m.matches()) {
            throw new IllegalArgumentException("Not a backup file: " + backup);
        }
        return m;
    }
}
