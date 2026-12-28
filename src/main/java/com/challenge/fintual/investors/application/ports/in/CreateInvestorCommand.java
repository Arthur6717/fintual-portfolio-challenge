package com.challenge.fintual.investors.application.ports.in;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * @param name           the investor's name, not blank (checked by the domain)
 * @param initialBalance 0 or more with at most two decimals (checked by Accounts), held in {@code GOVT}
 */
public record CreateInvestorCommand(String name, BigDecimal initialBalance) {

    public CreateInvestorCommand {
        Objects.requireNonNull(initialBalance, "initialBalance");
    }
}
