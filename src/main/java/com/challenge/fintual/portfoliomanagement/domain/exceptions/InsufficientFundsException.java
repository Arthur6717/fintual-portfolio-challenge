package com.challenge.fintual.portfoliomanagement.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The account's {@code GOVT} balance does not cover the cost of a buy's fillable quantity (FR-004, clarified
 * 2026-12-26): a buy never spends more than the balance. Mapped to 422 (research R9).
 *
 * <p>Portfolio Management's own exception, raised by its funds check before any unit is reserved. It never
 * imports the Accounts exception of the same name (architecture.md, "Between contexts").
 */
public class InsufficientFundsException extends DomainException {

    public InsufficientFundsException(UUID accountId, BigDecimal cost, BigDecimal balance) {
        super("Insufficient funds in account " + accountId + ": cost " + cost.toPlainString()
                + ", balance " + balance.toPlainString());
    }
}
