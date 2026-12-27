package com.challenge.fintual.accounts.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.DepositCommand;
import com.challenge.fintual.accounts.application.ports.in.GetBalanceQuery;
import com.challenge.fintual.accounts.application.ports.in.OpenAccountCommand;
import com.challenge.fintual.accounts.infrastructure.persistence.InMemoryAccountRepository;
import com.challenge.fintual.accounts.infrastructure.persistence.InMemoryDepositRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spec US2 scenario 8 (NFR-003): with the real in-memory adapters, 100 concurrent deposits of 10.00 into an
 * account with 0.00 end at exactly 1000.00, with 100 deposit records.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class DepositConcurrencyTest {

    private final InMemoryAccountRepository accounts = new InMemoryAccountRepository();
    private final InMemoryDepositRepository deposits = new InMemoryDepositRepository();
    private final DepositUseCase deposit = new DepositUseCase(accounts, deposits, Clock.systemUTC());

    @Test
    void shouldEndAtExactlyThousandWithHundredRecordsWhenHundredDepositsRunConcurrently() throws Exception {
        UUID accountId = new OpenAccountUseCase(accounts)
                .openAccount(new OpenAccountCommand(UUID.randomUUID(), new BigDecimal("0.00"))).accountId();

        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(16)) {
            for (int i = 0; i < 100; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return deposit.deposit(new DepositCommand(accountId, new BigDecimal("10.00")));
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
        }

        assertThat(new GetBalanceUseCase(accounts).getBalance(new GetBalanceQuery(accountId)).amount())
                .isEqualTo(new BigDecimal("1000.00"));
        assertThat(deposits.findByAccountId(accountId)).hasSize(100);
    }
}
