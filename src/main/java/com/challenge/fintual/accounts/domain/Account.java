package com.challenge.fintual.accounts.domain;

import com.challenge.fintual.accounts.domain.exceptions.InsufficientFundsException;
import com.challenge.fintual.accounts.domain.exceptions.InvalidAmountException;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * An investor's single investment account (FR-002). Its only state is its balance, which is all held in the
 * {@code GOVT} debt fund (FR-004): money not invested in stocks.
 *
 * <p>Invariants: the balance is never negative and always has exactly two decimals (FR-002, SC-005). Amounts
 * received are never truncated: one with more than two decimals is rejected (FR-005, FR-012).
 *
 * <p>Not thread-safe by design (the domain has no locks): it is changed only inside the repository's atomic
 * per-account update, on a copy (research R7).
 */
public final class Account {

    private final UUID id;
    private final UUID investorId;
    private BigDecimal balance;

    private Account(UUID id, UUID investorId, BigDecimal balance) {
        this.id = id;
        this.investorId = investorId;
        this.balance = balance;
    }

    /**
     * Opens the account of an investor with its initial balance (FR-001, FR-002).
     *
     * @param initialBalance 0 or more, with at most two decimals; stored with exactly two
     * @throws InvalidAmountException if the initial balance is negative or has more than two decimals
     */
    public static Account open(UUID investorId, BigDecimal initialBalance) {
        Objects.requireNonNull(investorId, "investorId");
        return new Account(UUID.randomUUID(), investorId,
                AmountRules.requireNonNegative(initialBalance, "Initial balance"));
    }

    /**
     * Adds money to the balance: a deposit (FR-012) or the proceeds of a sell (FR-003).
     *
     * @param amount greater than 0, with at most two decimals
     * @return the new balance
     * @throws InvalidAmountException if the amount is not positive or has more than two decimals
     */
    public BigDecimal increase(BigDecimal amount) {
        balance = balance.add(AmountRules.requirePositive(amount, "Amount"));
        return balance;
    }

    /**
     * Takes money from the balance: the cost of a buy (FR-004).
     *
     * @param amount greater than 0, with at most two decimals, and no more than the balance
     * @return the new balance, 0.00 or more
     * @throws InvalidAmountException     if the amount is not positive or has more than two decimals
     * @throws InsufficientFundsException if the amount exceeds the balance; the balance is left unchanged
     */
    public BigDecimal decrease(BigDecimal amount) {
        BigDecimal checked = AmountRules.requirePositive(amount, "Amount");
        if (checked.compareTo(balance) > 0) {
            throw new InsufficientFundsException(id, checked, balance);
        }
        balance = balance.subtract(checked);
        return balance;
    }

    /** A copy with the same id and balance, for the repository's copy-on-load/save (research R7). */
    public Account copy() {
        return new Account(id, investorId, balance);
    }

    public UUID id() {
        return id;
    }

    public UUID investorId() {
        return investorId;
    }

    /** The {@code GOVT} balance, with exactly two decimals. */
    public BigDecimal balance() {
        return balance;
    }
}
