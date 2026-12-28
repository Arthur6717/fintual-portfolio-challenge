package com.challenge.fintual.portfoliomanagement.application.ports.out;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The {@code GOVT} balance of the investor's account, owned by Accounts (FR-003, FR-004). Implemented by an
 * ACL adapter over Accounts' inbound ports. Each change is atomic inside Accounts (its short internal lock,
 * taken after the account lock; research R7).
 */
public interface AccountBalances {

    /** The account's current balance, with exactly two decimals. */
    BigDecimal balanceOf(UUID accountId);

    /**
     * Takes the cost of a buy from the balance (FR-004). Under the account lock, after the funds check, it
     * cannot fail: other buys are excluded and deposits only add.
     *
     * @param amount greater than 0, two decimals
     * @return the new balance
     */
    BigDecimal decrease(UUID accountId, BigDecimal amount);

    /**
     * Adds the proceeds of a sell to the balance (FR-003).
     *
     * @param amount greater than 0, two decimals
     * @return the new balance
     */
    BigDecimal increase(UUID accountId, BigDecimal amount);
}
