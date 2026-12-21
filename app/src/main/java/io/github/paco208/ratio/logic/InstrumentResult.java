package io.github.paco208.ratio.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.github.paco208.ratio.model.Lot;
import io.github.paco208.ratio.model.LotClosure;

/** FIFO result for one instrument. */
public final class InstrumentResult {

    private final String conid;
    private final List<Lot> openLots;
    private final List<LotClosure> closures;
    private final String problem;

    InstrumentResult(String conid, List<Lot> openLots, List<LotClosure> closures, String problem) {
        this.conid = conid;
        this.openLots = Collections.unmodifiableList(new ArrayList<>(openLots));
        this.closures = Collections.unmodifiableList(new ArrayList<>(closures));
        this.problem = problem;
    }

    public String getConid() {
        return conid;
    }

    /** Lots with shares left, oldest first. Empty if the instrument is blocked. */
    public List<Lot> getOpenLots() {
        return openLots;
    }

    /** Closed parts of lots in order of the sales. Empty if the instrument is blocked. */
    public List<LotClosure> getClosures() {
        return closures;
    }

    /** Why lots are not computed for this instrument (in Slovenian), or null. */
    public String getProblem() {
        return problem;
    }

    public boolean isBlocked() {
        return problem != null;
    }
}
