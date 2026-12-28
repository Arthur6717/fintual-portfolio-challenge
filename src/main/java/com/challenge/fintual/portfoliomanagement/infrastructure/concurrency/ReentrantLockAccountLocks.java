package com.challenge.fintual.portfoliomanagement.infrastructure.concurrency;

import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * {@link AccountLocks} as a keyed map of {@link ReentrantLock}s, one per account, created on first use with
 * {@link ConcurrentHashMap#computeIfAbsent}, so two threads always get the same lock for one account
 * (research R7). Different accounts never wait for each other.
 *
 * <p>Locks are never removed: accounts are never deleted, so there is at most one small lock per account.
 * The locks are reentrant, so an action may call another one for the same account without deadlocking.
 */
@Component
public class ReentrantLockAccountLocks implements AccountLocks {

    private final ConcurrentMap<UUID, ReentrantLock> locks = new ConcurrentHashMap<>();

    @Override
    public <T> T withLock(UUID accountId, Supplier<T> action) {
        Objects.requireNonNull(accountId, "accountId");
        ReentrantLock lock = locks.computeIfAbsent(accountId, id -> new ReentrantLock());
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
