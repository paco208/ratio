package io.github.paco208.ratio.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Everything Ratio stores in arhiv.json. */
public final class Archive {

    /** Version of the arhiv.json format written by this code. */
    public static final int CURRENT_FORMAT_VERSION = 1;

    private int formatVersion;
    private List<Instrument> instruments;
    private List<Trade> trades;
    private List<CashTransaction> cashTransactions;
    private List<CorporateAction> corporateActions;
    private List<ImportedStatement> statements;

    private Archive() {
        // for Gson: a file without formatVersion reads as version 0 and is rejected
    }

    /** Creates an empty archive in the current format. */
    public static Archive empty() {
        return new Archive(CURRENT_FORMAT_VERSION, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(), new ArrayList<>());
    }

    public Archive(int formatVersion, List<Instrument> instruments, List<Trade> trades,
                   List<CashTransaction> cashTransactions, List<CorporateAction> corporateActions,
                   List<ImportedStatement> statements) {
        this.formatVersion = formatVersion;
        this.instruments = new ArrayList<>(instruments);
        this.trades = new ArrayList<>(trades);
        this.cashTransactions = new ArrayList<>(cashTransactions);
        this.corporateActions = new ArrayList<>(corporateActions);
        this.statements = new ArrayList<>(statements);
    }

    public int getFormatVersion() {
        return formatVersion;
    }

    public List<Instrument> getInstruments() {
        return Collections.unmodifiableList(nonNull(instruments));
    }

    public List<Trade> getTrades() {
        return Collections.unmodifiableList(nonNull(trades));
    }

    public List<CashTransaction> getCashTransactions() {
        return Collections.unmodifiableList(nonNull(cashTransactions));
    }

    public List<CorporateAction> getCorporateActions() {
        return Collections.unmodifiableList(nonNull(corporateActions));
    }

    public List<ImportedStatement> getStatements() {
        return Collections.unmodifiableList(nonNull(statements));
    }

    private static <T> List<T> nonNull(List<T> list) {
        return list == null ? Collections.<T>emptyList() : list;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Archive)) return false;
        Archive a = (Archive) o;
        return formatVersion == a.formatVersion
                && getInstruments().equals(a.getInstruments())
                && getTrades().equals(a.getTrades())
                && getCashTransactions().equals(a.getCashTransactions())
                && getCorporateActions().equals(a.getCorporateActions())
                && getStatements().equals(a.getStatements());
    }

    @Override
    public int hashCode() {
        return Objects.hash(formatVersion, getInstruments(), getTrades(), getCashTransactions(), getCorporateActions(),
                getStatements());
    }
}
