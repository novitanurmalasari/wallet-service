package io.github.novitanurmalasari.wallet.account;

public enum AccountStatus {
    /** Can send and receive money. */
    ACTIVE,
    /** Blocked, for example during a fraud review: no money can move in or out. */
    FROZEN
}
