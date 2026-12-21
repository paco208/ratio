package io.github.paco208.ratio.model;

/** Corporate actions that Ratio recognises. */
public enum CorporateActionType {
    /** Forward split, IBKR type FS (for example 1 share becomes 4). */
    SPLIT,
    /** Reverse split, IBKR type RS (for example 10 shares become 1). */
    REVERSE_SPLIT
}
