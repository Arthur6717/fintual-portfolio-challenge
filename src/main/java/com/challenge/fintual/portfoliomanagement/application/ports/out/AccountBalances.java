package com.challenge.fintual.portfoliomanagement.application.ports.out;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The {@code GOVT} balance of the investor's account, owned by Accounts (FR-003, FR-004). Implemented by an
 * ACL adapter over Accounts' inbound ports; the decrease and increase used by orders are added with US3.
 */
public interface AccountBalances {

    /** The account's current balance, with exactly two decimals. */
    BigDecimal balanceOf(UUID accountId);
}
