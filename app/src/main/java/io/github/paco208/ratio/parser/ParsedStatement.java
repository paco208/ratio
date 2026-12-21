package io.github.paco208.ratio.parser;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.github.paco208.ratio.model.CashTransaction;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Trade;

/** What a parser read from one statement file. */
public final class ParsedStatement {

    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final List<Instrument> instruments;
    private final List<Trade> trades;
    private final List<CashTransaction> cashTransactions;
    private final List<CorporateAction> corporateActions;
    private final List<RowError> errors;
    private final int skippedRows;

    public ParsedStatement(LocalDate fromDate, LocalDate toDate, List<Instrument> instruments, List<Trade> trades,
                           List<CashTransaction> cashTransactions, List<CorporateAction> corporateActions,
                           List<RowError> errors, int skippedRows) {
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.instruments = Collections.unmodifiableList(new ArrayList<>(instruments));
        this.trades = Collections.unmodifiableList(new ArrayList<>(trades));
        this.cashTransactions = Collections.unmodifiableList(new ArrayList<>(cashTransactions));
        this.corporateActions = Collections.unmodifiableList(new ArrayList<>(corporateActions));
        this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
        this.skippedRows = skippedRows;
    }

    /** Start of the statement period, or null if the file does not say. */
    public LocalDate getFromDate() {
        return fromDate;
    }

    /** End of the statement period, or null if the file does not say. */
    public LocalDate getToDate() {
        return toDate;
    }

    public List<Instrument> getInstruments() {
        return instruments;
    }

    public List<Trade> getTrades() {
        return trades;
    }

    public List<CashTransaction> getCashTransactions() {
        return cashTransactions;
    }

    /** Stock splits; other corporate actions are skipped. */
    public List<CorporateAction> getCorporateActions() {
        return corporateActions;
    }

    /** Rows that could not be read; they are not in the lists above. */
    public List<RowError> getErrors() {
        return errors;
    }

    /** Rows left out on purpose and not reported, such as currency conversions or summary rows. */
    public int getSkippedRows() {
        return skippedRows;
    }
}
