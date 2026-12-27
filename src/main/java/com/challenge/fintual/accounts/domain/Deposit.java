package com.challenge.fintual.accounts.domain;

import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The minimal, immutable record of money received into an account (FR-012): id, account id, amount and
 * timestamp. There is no idempotency: a retried request is a second deposit with its own id.
 */
public final class Deposit {

    private final UUID id;
    private final UUID accountId;
    private final BigDecimal amount;
    private final Instant timestamp;

    private Deposit(UUID id, UUID accountId, BigDecimal amount, Instant timestamp) {
        this.id = id;
        this.accountId = accountId;
        this.amount = amount;
        this.timestamp = timestamp;
    }

    /**
     * Records money received into an account (FR-012).
     *
     * @param amount    greater than 0 with at most two decimals (trailing zeros do not count); stored with
     *                  exactly two, never truncated
     * @param timestamp when it was received, from the application's clock
     * @throws InvalidAmountException if the amount is not positive or has more than two decimals
     */
    public static Deposit receive(UUID accountId, BigDecimal amount, Instant timestamp) {
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(timestamp, "timestamp");
        return new Deposit(UUID.randomUUID(), accountId, AmountRules.requirePositive(amount, "Deposit amount"),
                timestamp);
    }

    public UUID id() {
        return id;
    }

    public UUID accountId() {
        return accountId;
    }

    /** The amount received, with exactly two decimals. */
    public BigDecimal amount() {
        return amount;
    }

    public Instant timestamp() {
        return timestamp;
    }
}
