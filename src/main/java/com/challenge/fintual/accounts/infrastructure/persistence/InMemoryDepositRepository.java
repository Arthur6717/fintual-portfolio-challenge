package com.challenge.fintual.accounts.infrastructure.persistence;

import com.challenge.fintual.accounts.application.ports.out.DepositRepository;
import com.challenge.fintual.accounts.domain.Deposit;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * The deposit records, in memory (FR-012, NFR-001). Deposits are immutable, so they are stored and returned
 * as they are; the {@link ConcurrentHashMap} makes concurrent saves safe (NFR-003).
 */
@Repository
public class InMemoryDepositRepository implements DepositRepository {

    private final ConcurrentMap<UUID, Deposit> deposits = new ConcurrentHashMap<>();

    @Override
    public void save(Deposit deposit) {
        deposits.put(deposit.id(), deposit);
    }

    @Override
    public List<Deposit> findByAccountId(UUID accountId) {
        return deposits.values().stream()
                .filter(deposit -> deposit.accountId().equals(accountId))
                .sorted(Comparator.comparing(Deposit::timestamp))
                .toList();
    }
}
