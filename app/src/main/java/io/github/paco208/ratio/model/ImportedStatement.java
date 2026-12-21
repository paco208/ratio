package io.github.paco208.ratio.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/** Record of a statement file that was imported into the archive. */
public final class ImportedStatement {

    /** SHA-256 of the file content, hex encoded; also the name of its copy in izpiski/. */
    private String sha256;
    private String fileName;
    private LocalDate fromDate;
    private LocalDate toDate;
    private LocalDateTime importedAt;

    private ImportedStatement() {
        // for Gson
    }

    public ImportedStatement(String sha256, String fileName, LocalDate fromDate, LocalDate toDate,
                             LocalDateTime importedAt) {
        this.sha256 = Objects.requireNonNull(sha256, "sha256");
        this.fileName = fileName;
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.importedAt = Objects.requireNonNull(importedAt, "importedAt");
    }

    public String getSha256() {
        return sha256;
    }

    public String getFileName() {
        return fileName;
    }

    public LocalDate getFromDate() {
        return fromDate;
    }

    public LocalDate getToDate() {
        return toDate;
    }

    public LocalDateTime getImportedAt() {
        return importedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ImportedStatement)) return false;
        ImportedStatement s = (ImportedStatement) o;
        return sha256.equals(s.sha256)
                && Objects.equals(fileName, s.fileName)
                && Objects.equals(fromDate, s.fromDate)
                && Objects.equals(toDate, s.toDate)
                && importedAt.equals(s.importedAt);
    }

    @Override
    public int hashCode() {
        return sha256.hashCode();
    }
}
