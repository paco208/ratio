package io.github.paco208.ratio.archive;

/** Summary of one statement import, shown to the user. */
public final class ImportResult {

    public enum Status {
        /** The statement was read and its new records were added (possibly none). */
        IMPORTED,
        /** A file with the same content was imported before; nothing changed. */
        ALREADY_IMPORTED,
        /** The file could not be read as a statement; nothing changed. */
        FAILED
    }

    private final Status status;
    private final String fileName;
    private final int addedTrades;
    private final int duplicateTrades;
    private final int addedCashTransactions;
    private final int duplicateCashTransactions;
    private final int skippedRows;
    private final int errors;
    private final String failureReason;

    ImportResult(Status status, String fileName, int addedTrades, int duplicateTrades, int addedCashTransactions,
                 int duplicateCashTransactions, int skippedRows, int errors, String failureReason) {
        this.status = status;
        this.fileName = fileName;
        this.addedTrades = addedTrades;
        this.duplicateTrades = duplicateTrades;
        this.addedCashTransactions = addedCashTransactions;
        this.duplicateCashTransactions = duplicateCashTransactions;
        this.skippedRows = skippedRows;
        this.errors = errors;
        this.failureReason = failureReason;
    }

    static ImportResult alreadyImported(String fileName) {
        return new ImportResult(Status.ALREADY_IMPORTED, fileName, 0, 0, 0, 0, 0, 0, null);
    }

    static ImportResult failed(String fileName, String reason) {
        return new ImportResult(Status.FAILED, fileName, 0, 0, 0, 0, 0, 1, reason);
    }

    public Status getStatus() {
        return status;
    }

    public String getFileName() {
        return fileName;
    }

    public int getAddedTrades() {
        return addedTrades;
    }

    public int getDuplicateTrades() {
        return duplicateTrades;
    }

    public int getAddedCashTransactions() {
        return addedCashTransactions;
    }

    public int getDuplicateCashTransactions() {
        return duplicateCashTransactions;
    }

    /** Rows left out on purpose (currency conversions, summaries, deposits). */
    public int getSkippedRows() {
        return skippedRows;
    }

    /** Problems written to napake.log during this import. */
    public int getErrors() {
        return errors;
    }

    /** Why the import failed, or null. */
    public String getFailureReason() {
        return failureReason;
    }
}
