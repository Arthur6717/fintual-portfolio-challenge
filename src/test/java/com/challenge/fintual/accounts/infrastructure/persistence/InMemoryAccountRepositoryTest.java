package com.challenge.fintual.accounts.infrastructure.persistence;

import com.challenge.fintual.accounts.domain.Account;
import com.challenge.fintual.accounts.domain.exceptions.InsufficientFundsException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * NFR-003 and research R7: every balance change is atomic per account, so concurrent changes never lose an
 * update; stored accounts are never shared with callers. Concurrent tests have a timeout, so a deadlock fails.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class InMemoryAccountRepositoryTest {

    private final InMemoryAccountRepository repository = new InMemoryAccountRepository();

    @Test
    void shouldEndAtExactlyTheSumWhenHundredDepositsOfTenRunConcurrently() throws Exception {
        Account account = added("0.00");

        concurrently(100, () -> repository.update(account.id(), stored -> stored.increase(new BigDecimal("10.00"))));

        assertThat(balanceOf(account)).isEqualTo(new BigDecimal("1000.00"));
    }

    @Test
    void shouldNeverLoseAnUpdateWhenIncreasesAndDecreasesInterleave() throws Exception {
        Account account = added("500.00");
        AtomicInteger calls = new AtomicInteger();

        concurrently(200, () -> calls.incrementAndGet() % 2 == 0
                ? repository.update(account.id(), stored -> stored.increase(new BigDecimal("3.00")))
                : repository.update(account.id(), stored -> stored.decrease(new BigDecimal("2.00"))));

        // 100 increases of 3.00 and 100 decreases of 2.00; 500.00 always covers the decreases.
        assertThat(balanceOf(account)).isEqualTo(new BigDecimal("600.00"));
    }

    @Test
    void shouldNeverGoBelowZeroWhenConcurrentDecreasesExceedTheBalance() throws Exception {
        Account account = added("100.00");
        AtomicInteger rejected = new AtomicInteger();

        concurrently(30, () -> {
            try {
                return repository.update(account.id(), stored -> stored.decrease(new BigDecimal("7.00")));
            } catch (InsufficientFundsException expected) {
                rejected.incrementAndGet();
                return null;
            }
        });

        // 14 decreases of 7.00 fit in 100.00; the other 16 are rejected.
        assertThat(rejected).hasValue(16);
        assertThat(balanceOf(account)).isEqualTo(new BigDecimal("2.00"));
    }

    @Test
    void shouldLeaveTheStoredBalanceUnchangedWhenTheChangeFails() {
        Account account = added("100.00");

        assertThatThrownBy(() -> repository.update(account.id(), stored -> stored.decrease(new BigDecimal("100.01"))))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(balanceOf(account)).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void shouldReturnWhatTheChangeReturnedWhenTheAccountExists() {
        Account account = added("100.00");

        assertThat(repository.update(account.id(), stored -> stored.increase(new BigDecimal("1.00"))))
                .contains(new BigDecimal("101.00"));
    }

    @Test
    void shouldReturnEmptyWhenTheUpdatedAccountIsUnknown() {
        assertThat(repository.update(UUID.randomUUID(), stored -> stored.increase(BigDecimal.ONE))).isEmpty();
    }

    @Test
    void shouldReturnACopyWhenLoaded() {
        Account account = added("100.00");

        repository.findById(account.id()).orElseThrow().increase(new BigDecimal("50.00"));

        assertThat(balanceOf(account)).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void shouldStoreACopyWhenAdded() {
        Account account = Account.open(UUID.randomUUID(), new BigDecimal("100.00"));
        repository.addIfInvestorHasNoAccount(account);

        account.increase(new BigDecimal("50.00"));

        assertThat(balanceOf(account)).isEqualTo(new BigDecimal("100.00"));
    }

    @Test
    void shouldFindTheAccountByItsInvestorWhenAdded() {
        Account account = added("100.00");

        assertThat(repository.findByInvestorId(account.investorId()))
                .hasValueSatisfying(found -> assertThat(found.id()).isEqualTo(account.id()));
        assertThat(repository.findByInvestorId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void shouldRefuseASecondAccountWhenTheInvestorAlreadyHasOne() {
        Account first = added("100.00");
        Account second = Account.open(first.investorId(), new BigDecimal("50.00"));

        assertThat(repository.addIfInvestorHasNoAccount(second)).isFalse();
        assertThat(repository.findById(second.id())).isEmpty();
        assertThat(repository.findByInvestorId(first.investorId()))
                .hasValueSatisfying(found -> assertThat(found.id()).isEqualTo(first.id()));
    }

    @Test
    void shouldAcceptExactlyOneAccountWhenOneInvestorOpensSeveralConcurrently() throws Exception {
        UUID investorId = UUID.randomUUID();

        List<Boolean> added = concurrently(20,
                () -> repository.addIfInvestorHasNoAccount(Account.open(investorId, new BigDecimal("1.00"))));

        assertThat(added).containsOnlyOnce(true);
    }

    private Account added(String balance) {
        Account account = Account.open(UUID.randomUUID(), new BigDecimal(balance));
        assertThat(repository.addIfInvestorHasNoAccount(account)).isTrue();
        return account;
    }

    private BigDecimal balanceOf(Account account) {
        return repository.findById(account.id()).orElseThrow().balance();
    }

    private static <T> List<T> concurrently(int tasks, Callable<T> task) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < tasks; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get(5, TimeUnit.SECONDS));
            }
            return results;
        }
    }
}
