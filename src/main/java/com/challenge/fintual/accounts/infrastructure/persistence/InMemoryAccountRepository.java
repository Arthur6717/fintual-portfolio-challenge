package com.challenge.fintual.accounts.infrastructure.persistence;

import com.challenge.fintual.accounts.application.ports.out.AccountRepository;
import com.challenge.fintual.accounts.domain.Account;
import org.springframework.stereotype.Repository;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

/**
 * The accounts, in memory (FR-002, NFR-001).
 *
 * <p>Thread safety (NFR-003; research R7):
 * <ul>
 *   <li>{@link #update} runs the change inside {@link ConcurrentHashMap#computeIfPresent}, which is atomic per
 *       key: Accounts' "short internal lock". The change works on a copy that replaces the stored entity only
 *       when it succeeds, so a failing change (e.g. insufficient funds) leaves the balance untouched.</li>
 *   <li>Stored accounts are never handed out: loads return copies and adds store copies.</li>
 *   <li>One account per investor is enforced by {@link ConcurrentHashMap#putIfAbsent} on an investor index,
 *       so two concurrent openings for one investor cannot both succeed.</li>
 * </ul>
 */
@Repository
public class InMemoryAccountRepository implements AccountRepository {

    private final ConcurrentMap<UUID, Account> accounts = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, UUID> accountIdByInvestorId = new ConcurrentHashMap<>();

    @Override
    public boolean addIfInvestorHasNoAccount(Account account) {
        if (accountIdByInvestorId.putIfAbsent(account.investorId(), account.id()) != null) {
            return false;
        }
        accounts.put(account.id(), account.copy());
        return true;
    }

    @Override
    public Optional<Account> findById(UUID accountId) {
        return Optional.ofNullable(accounts.get(accountId)).map(Account::copy);
    }

    @Override
    public Optional<Account> findByInvestorId(UUID investorId) {
        return Optional.ofNullable(accountIdByInvestorId.get(investorId)).flatMap(this::findById);
    }

    @Override
    public <T> Optional<T> update(UUID accountId, Function<Account, T> change) {
        var result = new Object() {
            T value;
        };
        Account updated = accounts.computeIfPresent(accountId, (id, stored) -> {
            Account copy = stored.copy();
            result.value = Objects.requireNonNull(change.apply(copy), "an account change must return a value");
            return copy;
        });
        return updated == null ? Optional.empty() : Optional.of(result.value);
    }
}
