package com.challenge.fintual.portfoliomanagement.application.ports.out;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * One lock per investor account (architecture.md, "Thread safety"; research R7). Orders, allocation changes,
 * seeding and the portfolio view run under it, so they never interleave on one account. Prices are always
 * fetched before taking it, so no price latency is paid while holding it.
 *
 * <p>Lock order: this lock first, then the short internal lock of Accounts or Market Data, which never calls
 * another context. No cycle can form, so no deadlock is possible.
 */
public interface AccountLocks {

    /**
     * Runs {@code action} while holding the account's lock, and releases it afterwards, also when the action
     * throws.
     *
     * @return what {@code action} returned
     */
    <T> T withLock(UUID accountId, Supplier<T> action);
}
