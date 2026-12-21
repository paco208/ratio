package io.github.paco208.ratio.model;

/** Kinds of cash transactions that Ratio keeps in the archive. */
public enum CashTransactionType {
    DIVIDEND,
    /** Paid by the lender of shares instead of a dividend; kept apart because it may be taxed differently. */
    PAYMENT_IN_LIEU_OF_DIVIDEND,
    WITHHOLDING_TAX,
    INTEREST
}
