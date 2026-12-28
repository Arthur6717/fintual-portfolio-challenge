package com.challenge.fintual.accounts.application.ports.in;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * @param accountId the account to credit
 * @param amount    greater than 0 with at most two decimals
 */
public record IncreaseBalanceCommand(UUID accountId, BigDecimal amount) {

    public IncreaseBalanceCommand {
        Objects.requireNonNull(accountId, "accountId");
        Objects.requireNonNull(amount, "amount");
    }
}
