package com.challenge.fintual.portfoliomanagement.infrastructure.concurrency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Research R7: one lock per account. Actions on the same account never overlap; actions on different accounts
 * never wait for each other. Every test has a timeout, so a deadlock fails.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class ReentrantLockAccountLocksTest {

    private final ReentrantLockAccountLocks locks = new ReentrantLockAccountLocks();

    @Test
    void shouldNeverRunTwoActionsAtOnceWhenTheyLockTheSameAccount() throws Exception {
        UUID accountId = UUID.randomUUID();
        AtomicInteger running = new AtomicInteger();
        AtomicInteger maxRunning = new AtomicInteger();
        int[] unsafeCounter = {0};

        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 200; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return locks.withLock(accountId, () -> {
                        maxRunning.accumulateAndGet(running.incrementAndGet(), Math::max);
                        unsafeCounter[0]++;
                        Thread.yield();
                        running.decrementAndGet();
                        return null;
                    });
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
        }

        assertThat(maxRunning).hasValue(1);
        assertThat(unsafeCounter[0]).isEqualTo(200);
    }

    @Test
    void shouldNotWaitWhenAnotherAccountIsLocked() throws Exception {
        UUID busyAccount = UUID.randomUUID();
        UUID freeAccount = UUID.randomUUID();
        CountDownLatch busyHeld = new CountDownLatch(1);
        CountDownLatch releaseBusy = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<?> busy = executor.submit(() -> locks.withLock(busyAccount, () -> {
                busyHeld.countDown();
                await(releaseBusy);
                return null;
            }));
            assertThat(busyHeld.await(5, TimeUnit.SECONDS)).isTrue();

            Future<String> free = executor.submit(() -> locks.withLock(freeAccount, () -> "done"));

            assertThat(free.get(2, TimeUnit.SECONDS)).isEqualTo("done");
            assertThat(busy).isNotDone();
            releaseBusy.countDown();
            busy.get(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void shouldReleaseTheLockWhenTheActionThrows() throws Exception {
        UUID accountId = UUID.randomUUID();

        assertThatThrownBy(() -> locks.withLock(accountId, () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            assertThat(executor.submit(() -> locks.withLock(accountId, () -> "acquired")).get(2, TimeUnit.SECONDS))
                    .isEqualTo("acquired");
        }
    }

    @Test
    void shouldReturnWhatTheActionReturnedWhenItCompletes() {
        assertThat(locks.withLock(UUID.randomUUID(), () -> 42)).isEqualTo(42);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("latch not released in time");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }
}
