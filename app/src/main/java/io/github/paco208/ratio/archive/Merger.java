package io.github.paco208.ratio.archive;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.paco208.ratio.model.Archive;
import io.github.paco208.ratio.model.CashTransaction;
import io.github.paco208.ratio.model.CorporateAction;
import io.github.paco208.ratio.model.ImportedStatement;
import io.github.paco208.ratio.model.Instrument;
import io.github.paco208.ratio.model.Trade;
import io.github.paco208.ratio.parser.ParsedStatement;

/**
 * Adds only new records to the archive: trades by ibTradeId, cash transactions by ibTransactionId,
 * corporate actions by their id, instruments by conid. A record that is already archived is never changed; if its data differs,
 * that is reported as a conflict.
 */
public final class Merger {

    public MergeResult merge(Archive archive, ParsedStatement parsed, ImportedStatement statement) {
        Map<String, Instrument> instruments = new LinkedHashMap<>();
        for (Instrument i : archive.getInstruments()) {
            instruments.put(i.getConid(), i);
        }
        for (Instrument i : parsed.getInstruments()) {
            if (!instruments.containsKey(i.getConid())) {
                instruments.put(i.getConid(), i);
            }
        }

        List<String> conflicts = new ArrayList<>();

        Map<String, Trade> trades = new LinkedHashMap<>();
        for (Trade t : archive.getTrades()) {
            trades.put(t.getIbTradeId(), t);
        }
        int addedTrades = 0;
        int duplicateTrades = 0;
        for (Trade t : parsed.getTrades()) {
            Trade existing = trades.get(t.getIbTradeId());
            if (existing == null) {
                trades.put(t.getIbTradeId(), t);
                addedTrades++;
            } else {
                duplicateTrades++;
                if (!existing.equals(t)) {
                    conflicts.add("Posel " + t.getIbTradeId()
                            + " je že v arhivu z drugačnimi podatki; ohranjen je obstoječi");
                }
            }
        }

        Map<String, CashTransaction> cash = new LinkedHashMap<>();
        for (CashTransaction c : archive.getCashTransactions()) {
            cash.put(c.getIbTransactionId(), c);
        }
        int addedCash = 0;
        int duplicateCash = 0;
        for (CashTransaction c : parsed.getCashTransactions()) {
            CashTransaction existing = cash.get(c.getIbTransactionId());
            if (existing == null) {
                cash.put(c.getIbTransactionId(), c);
                addedCash++;
            } else {
                duplicateCash++;
                if (!existing.equals(c)) {
                    conflicts.add("Transakcija " + c.getIbTransactionId()
                            + " je že v arhivu z drugačnimi podatki; ohranjena je obstoječa");
                }
            }
        }

        Map<String, CorporateAction> actions = new LinkedHashMap<>();
        for (CorporateAction a : archive.getCorporateActions()) {
            actions.put(a.getIbActionId(), a);
        }
        List<CorporateAction> addedActions = new ArrayList<>();
        for (CorporateAction a : parsed.getCorporateActions()) {
            if (!actions.containsKey(a.getIbActionId())) {
                actions.put(a.getIbActionId(), a);
                addedActions.add(a);
            }
        }
        List<CorporateAction> sortedActions = new ArrayList<>(actions.values());
        sortedActions.sort((a, b) -> {
            int byDate = a.getDate().compareTo(b.getDate());
            return byDate != 0 ? byDate : a.getIbActionId().compareTo(b.getIbActionId());
        });

        List<Trade> sortedTrades = new ArrayList<>(trades.values());
        sortedTrades.sort((a, b) -> {
            int byTime = a.getDateTime().compareTo(b.getDateTime());
            return byTime != 0 ? byTime : a.getIbTradeId().compareTo(b.getIbTradeId());
        });
        List<CashTransaction> sortedCash = new ArrayList<>(cash.values());
        sortedCash.sort((a, b) -> {
            int byDate = a.getDate().compareTo(b.getDate());
            return byDate != 0 ? byDate : a.getIbTransactionId().compareTo(b.getIbTransactionId());
        });
        List<ImportedStatement> statements = new ArrayList<>(archive.getStatements());
        statements.add(statement);

        Archive merged = new Archive(Archive.CURRENT_FORMAT_VERSION, new ArrayList<>(instruments.values()),
                sortedTrades, sortedCash, sortedActions, statements);
        return new MergeResult(merged, addedTrades, duplicateTrades, addedCash, duplicateCash, addedActions,
                conflicts);
    }
}
