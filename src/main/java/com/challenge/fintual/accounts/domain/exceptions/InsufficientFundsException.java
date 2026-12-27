package com.challenge.fintual.accounts.domain.exceptions;

import com.challenge.fintual.shared.domain.exceptions.DomainException;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A decrease asks for more money than the account's {@code GOVT} balance holds: a buy never spends more than
 * the balance (FR-004), and the balance is never negative (FR-002). Mapped to 422 (research R9).
 */
public class InsufficientFundsException extends DomainException {

    public InsufficientFundsException(UUID accountId, BigDecimal requested, BigDecimal balance) {
        super("Insufficient funds in account " + accountId + ": requested " + requested.toPlainString()
                + ", balance " + balance.toPlainString());
    }
}
