package io.github.paco208.ratio.archive;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeParseException;
import java.util.Objects;

import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.CashTransaction;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.ImportedStatement;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Trade;

/** Reads and writes arhiv.json. Every write is preceded by a backup and is atomic. */
public final class ArchiveStore {

    private final Path archiveFile;
    private final BackupManager backups;
    private final Gson gson = ArchiveJson.create();

    public ArchiveStore(Path archiveFile, BackupManager backups) {
        this.archiveFile = Objects.requireNonNull(archiveFile, "archiveFile");
        this.backups = Objects.requireNonNull(backups, "backups");
    }

    /**
     * Loads the archive. A missing file gives an empty archive.
     *
     * @throws ArchiveCorruptedException if the file is empty, invalid or from a newer format version;
     *                                   the file is not changed
     */
    public Archive load() throws IOException {
        if (!Files.exists(archiveFile)) {
            return Archive.empty();
        }
        return read(archiveFile);
    }

    /** Backs up the current archive (if there is one) and atomically replaces it. */
    public void save(Archive archive) throws IOException {
        Objects.requireNonNull(archive, "archive");
        byte[] json = gson.toJson(archive).getBytes(StandardCharsets.UTF_8);
        if (Files.exists(archiveFile)) {
            backups.backup(archiveFile);
        }
        AtomicFiles.write(archiveFile, json);
    }

    /**
     * Replaces the archive with a backup after checking that the backup can be read.
     *
     * @return the restored archive
     * @throws ArchiveCorruptedException if the backup itself cannot be read; nothing is changed
     */
    public Archive restore(Path backup) throws IOException {
        Archive restored = read(backup);
        backups.restore(backup, archiveFile);
        return restored;
    }

    private Archive read(Path file) throws IOException {
        String json = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        if (json.trim().isEmpty()) {
            throw new ArchiveCorruptedException("Archive file is empty: " + file.getFileName());
        }
        Archive archive;
        try {
            archive = gson.fromJson(json, Archive.class);
        } catch (JsonParseException | IllegalStateException | DateTimeParseException | NumberFormatException e) {
            throw new ArchiveCorruptedException("Archive file is not valid: " + file.getFileName(), e);
        }
        validate(archive, file);
        return archive;
    }

    private static void validate(Archive archive, Path file) throws ArchiveCorruptedException {
        if (archive == null) {
            throw new ArchiveCorruptedException("Archive file is empty: " + file.getFileName());
        }
        int version = archive.getFormatVersion();
        if (version < 1) {
            throw new ArchiveCorruptedException("Archive file has no format version: " + file.getFileName());
        }
        if (version > Archive.CURRENT_FORMAT_VERSION) {
            throw new ArchiveCorruptedException("Archive format version " + version
                    + " is newer than supported version " + Archive.CURRENT_FORMAT_VERSION);
        }
        for (Instrument i : archive.getInstruments()) {
            require(i != null && i.getConid() != null, "instrument", file);
        }
        for (Trade t : archive.getTrades()) {
            require(t != null && t.getIbTradeId() != null && t.getDateTime() != null && t.getConid() != null
                    && t.getQuantity() != null && t.getPrice() != null && t.getCommission() != null
                    && t.getCurrency() != null && t.getFxRateToEur() != null, "trade", file);
        }
        for (CashTransaction c : archive.getCashTransactions()) {
            require(c != null && c.getIbTransactionId() != null && c.getDate() != null && c.getType() != null
                    && c.getAmount() != null && c.getCurrency() != null && c.getFxRateToEur() != null,
                    "cash transaction", file);
        }
        for (CorporateAction a : archive.getCorporateActions()) {
            require(a != null && a.getIbActionId() != null && a.getDate() != null && a.getConid() != null
                    && a.getType() != null, "corporate action", file);
        }
        for (ImportedStatement s : archive.getStatements()) {
            require(s != null && s.getSha256() != null && s.getImportedAt() != null, "statement", file);
        }
    }

    private static void require(boolean ok, String what, Path file) throws ArchiveCorruptedException {
        if (!ok) {
            throw new ArchiveCorruptedException("Archive file has an incomplete " + what + ": " + file.getFileName());
        }
    }
}
