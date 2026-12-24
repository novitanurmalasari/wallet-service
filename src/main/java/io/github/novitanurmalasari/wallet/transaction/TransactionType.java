package io.github.novitanurmalasari.wallet.transaction;

public enum TransactionType {
    /** Money comes in from outside the wallet (bank transfer, card, ...). */
    TOP_UP,
    /** Money leaves the wallet to an outside destination. */
    WITHDRAWAL,
    /** Money moves between two wallet accounts. */
    TRANSFER
}
