package io.github.paco208.ratio.archive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.github.paco208.ratio.model.Archive;

/** Outcome of merging one parsed statement into the archive. */
public final class MergeResult {

    private final Archive archive;
    private final int addedTrades;
    private final int duplicateTrades;
    private final int addedCashTransactions;
    private final int duplicateCashTransactions;
    private final List<String> conflicts;

    MergeResult(Archive archive, int addedTrades, int duplicateTrades, int addedCashTransactions,
                int duplicateCashTransactions, List<String> conflicts) {
        this.archive = archive;
        this.addedTrades = addedTrades;
        this.duplicateTrades = duplicateTrades;
        this.addedCashTransactions = addedCashTransactions;
        this.duplicateCashTransactions = duplicateCashTransactions;
        this.conflicts = Collections.unmodifiableList(new ArrayList<>(conflicts));
    }

    /** The archive with the new records added. */
    public Archive getArchive() {
        return archive;
    }

    public int getAddedTrades() {
        return addedTrades;
    }

    /** Trades already in the archive (including conflicts), not added again. */
    public int getDuplicateTrades() {
        return duplicateTrades;
    }

    public int getAddedCashTransactions() {
        return addedCashTransactions;
    }

    public int getDuplicateCashTransactions() {
        return duplicateCashTransactions;
    }

    /** Records whose id was already in the archive with different data; the archived record was kept. */
    public List<String> getConflicts() {
        return conflicts;
    }
}
