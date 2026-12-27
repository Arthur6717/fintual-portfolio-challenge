package com.challenge.fintual.accounts.application.ports.out;

import com.challenge.fintual.accounts.domain.Account;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * The investment accounts (FR-002), one per investor.
 *
 * <p>Thread safety (NFR-003; research R7) lives here, not in the domain: {@link #update} applies a balance
 * change to one account atomically. This is Accounts' "short internal lock", taken after the order account
 * lock of Portfolio Management and never calling out, so no lock cycle can form.
 */
public interface AccountRepository {

    /**
     * Stores a new account unless its investor already has one, atomically, so one investor can never end up
     * with two accounts (FR-002).
     *
     * @return {@code true} if stored; {@code false} if the investor already has an account (nothing stored)
     */
    boolean addIfInvestorHasNoAccount(Account account);

    /** A copy of the account, or empty when it does not exist. */
    Optional<Account> findById(UUID accountId);

    /** A copy of the investor's account, or empty when the investor has none. */
    Optional<Account> findByInvestorId(UUID investorId);

    /**
     * Applies {@code change} to the account atomically with respect to every other update of the same account,
     * and stores the result. If {@code change} throws, nothing is stored. The change must be a pure domain
     * operation that returns a non-null value and never calls another context or repository.
     *
     * @return what {@code change} returned, or empty when the account does not exist
     */
    <T> Optional<T> update(UUID accountId, Function<Account, T> change);
}
