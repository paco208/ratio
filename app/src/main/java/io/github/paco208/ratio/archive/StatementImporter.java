package io.github.paco208.ratio.archive;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import io.github.paco208.ratio.log.ErrorLog;
import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.CorporateActionType;
import io.github.paco208.ratio.model.ImportedStatement;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.parser.IbkrXmlParser;
import io.github.paco208.ratio.parser.ParsedStatement;
import io.github.paco208.ratio.parser.RowError;
import io.github.paco208.ratio.parser.StatementFormatException;

/**
 * Imports one statement file: skips it if the same content was imported before, parses it,
 * logs bad rows to napake.log, keeps an unchanged copy in izpiski/ and saves the merged archive.
 */
public final class StatementImporter {

    private final ArchivePaths paths;
    private final ArchiveStore store;
    private final ErrorLog errorLog;
    private final Clock clock;
    private final Merger merger = new Merger();

    public StatementImporter(ArchivePaths paths, ArchiveStore store, ErrorLog errorLog, Clock clock) {
        this.paths = Objects.requireNonNull(paths, "paths");
        this.store = Objects.requireNonNull(store, "store");
        this.errorLog = Objects.requireNonNull(errorLog, "errorLog");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * @param content  the statement file, unchanged
     * @param fileName its name, for napake.log and the list of imported statements
     * @throws ArchiveCorruptedException if the archive cannot be read; nothing is imported
     * @throws IOException               if a file cannot be written
     */
    public ImportResult importStatement(byte[] content, String fileName) throws IOException {
        Archive archive = store.load();
        String hash = sha256(content);
        if (archive.getStatements().stream().anyMatch(s -> s.getSha256().equals(hash))) {
            return ImportResult.alreadyImported(fileName);
        }

        ParsedStatement parsed;
        try {
            parsed = parse(content);
        } catch (StatementFormatException e) {
            errorLog.log(fileName, e.getLine(), e.getMessage());
            return ImportResult.failed(fileName, e.getMessage());
        }

        ImportedStatement statement = new ImportedStatement(hash, fileName, parsed.getFromDate(), parsed.getToDate(),
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        MergeResult merged = merger.merge(archive, parsed, statement);

        for (RowError error : parsed.getErrors()) {
            errorLog.log(fileName, error.getLine(), error.getReason());
        }
        for (String conflict : merged.getConflicts()) {
            errorLog.log(fileName, null, conflict);
        }
        for (CorporateAction split : merged.getAddedCorporateActions()) {
            errorLog.log(fileName, null, splitMessage(split, merged.getArchive()));
        }

        Path copy = paths.statementsDir().resolve(hash);
        if (!Files.exists(copy)) {
            AtomicFiles.write(copy, content);
        }
        store.save(merged.getArchive());

        return new ImportResult(ImportResult.Status.IMPORTED, fileName, merged.getAddedTrades(),
                merged.getDuplicateTrades(), merged.getAddedCashTransactions(),
                merged.getDuplicateCashTransactions(), parsed.getSkippedRows(),
                parsed.getErrors().size() + merged.getConflicts().size(), null);
    }

    private static String splitMessage(CorporateAction split, Archive archive) {
        String name = split.getConid();
        for (Instrument i : archive.getInstruments()) {
            if (i.getConid().equals(split.getConid()) && i.getSymbol() != null) {
                name = i.getSymbol();
            }
        }
        String kind = split.getType() == CorporateActionType.REVERSE_SPLIT ? "obratna delitev" : "delitev";
        return "Zaznana " + kind + " delnic " + name + " dne " + split.getDate()
                + "; loti za ta instrument se ne računajo";
    }

    private static ParsedStatement parse(byte[] content) throws StatementFormatException {
        if (looksLikeXml(content)) {
            return new IbkrXmlParser().parse(content);
        }
        if (isBlank(content)) {
            throw new StatementFormatException("Datoteka je prazna");
        }
        throw new StatementFormatException("Neznana oblika datoteke; Ratio zaenkrat bere samo Flex Query XML");
    }

    private static boolean looksLikeXml(byte[] content) {
        int i = 0;
        // UTF-8 byte order mark
        if (content.length >= 3 && (content[0] & 0xFF) == 0xEF && (content[1] & 0xFF) == 0xBB
                && (content[2] & 0xFF) == 0xBF) {
            i = 3;
        }
        while (i < content.length && Character.isWhitespace(content[i])) {
            i++;
        }
        return i < content.length && content[i] == '<';
    }

    private static boolean isBlank(byte[] content) {
        for (byte b : content) {
            if (!Character.isWhitespace(b)) {
                return false;
            }
        }
        return true;
    }

    static String sha256(byte[] content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(content);
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
