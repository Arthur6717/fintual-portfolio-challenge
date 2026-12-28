package com.challenge.fintual.accounts.application.ports.in;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A recorded deposit (FR-012).
 *
 * @param depositId the id of the deposit record
 * @param accountId the account that received it
 * @param amount    the amount deposited, with exactly two decimals
 * @param balance   the account's {@code GOVT} balance right after this deposit, with exactly two decimals
 * @param timestamp when it was received
 */
public record DepositResult(UUID depositId, UUID accountId, BigDecimal amount, BigDecimal balance,
                            Instant timestamp) {
}
