package com.challenge.fintual.accounts.application.ports.in;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * @param investorId     the investor who owns the account
 * @param initialBalance 0 or more with at most two decimals, checked by the domain
 */
public record OpenAccountCommand(UUID investorId, BigDecimal initialBalance) {

    public OpenAccountCommand {
        Objects.requireNonNull(investorId, "investorId");
        Objects.requireNonNull(initialBalance, "initialBalance");
    }
}
