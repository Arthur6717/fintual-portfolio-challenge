package com.challenge.fintual.accounts.application.ports.in;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * @param accountId the account receiving the money
 * @param amount    greater than 0 with at most two decimals, checked by the domain; never truncated
 */
public record DepositCommand(UUID accountId, BigDecimal amount) {

    public DepositCommand {
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(amount, "amount");
    }
}
