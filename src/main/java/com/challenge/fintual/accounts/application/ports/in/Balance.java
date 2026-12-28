package com.challenge.fintual.accounts.application.ports.in;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * @param accountId the account
 * @param amount    its {@code GOVT} balance, 0.00 or more, with exactly two decimals
 */
public record Balance(UUID accountId, BigDecimal amount) {
}
