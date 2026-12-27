package com.challenge.fintual.marketdata.infrastructure.persistence;

import com.challenge.fintual.marketdata.domain.StockAvailability;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import com.challenge.fintual.marketdata.testsupport.MarketDataPropertiesFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * FR-010 and NFR-003: reservations and returns are atomic per ticker, so concurrent requests never reserve
 * more units than available and {@code 0 ≤ available ≤ max} always holds. Concurrent tests have a timeout.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class InMemoryStockAvailabilityRepositoryTest {

    private final InMemoryStockAvailabilityRepository repository = new InMemoryStockAvailabilityRepository(
            new FixedStockCatalog("AAPL", "MSFT"), MarketDataPropertiesFixture.defaults().maxUnitsPerStock(100).build());

    @Test
    void shouldStartEveryCatalogStockAtTheMaximumWhenCreated() {
        assertThat(repository.findByTicker("AAPL")).hasValueSatisfying(availability -> {
            assertThat(availability.availableUnits()).isEqualTo(100);
            assertThat(availability.maxUnits()).isEqualTo(100);
        });
        assertThat(repository.findByTicker("MSFT")).isPresent();
        assertThat(repository.findByTicker("GOVT")).isEmpty();
    }

    @Test
    void shouldNeverReserveMoreThanAvailableWhenAllOrNothingReservationsRunConcurrently() throws Exception {
        // 30 requests of 7 units (210) on 100 units: exactly 14 succeed (98 units), the others get nothing.
        List<Long> reserved = concurrently(30, () -> repository.update("AAPL", stock -> stock.reserveAllOrNothing(7)));

        assertThat(reserved).allSatisfy(units -> assertThat(units).isIn(0L, 7L));
        assertThat(reserved.stream().mapToLong(Long::longValue).sum()).isEqualTo(98);
        assertThat(available("AAPL")).isEqualTo(2);
    }

    @Test
    void shouldNeverReserveMoreThanAvailableWhenUpToReservationsRunConcurrently() throws Exception {
        List<Long> reserved = concurrently(30, () -> repository.update("AAPL", stock -> stock.reserveUpTo(7)));

        assertThat(reserved.stream().mapToLong(Long::longValue).sum()).isEqualTo(100);
        assertThat(reserved).filteredOn(units -> units > 0 && units < 7).hasSizeLessThanOrEqualTo(1);
        assertThat(available("AAPL")).isZero();
    }

    @Test
    void shouldNeverReserveMoreThanAvailableWhenBothModesRunConcurrently() throws Exception {
        List<Long> reserved = concurrently(40, new Supplier<>() {
            private final AtomicInteger calls = new AtomicInteger();

            @Override
            public Long get() {
                boolean allOrNothing = calls.incrementAndGet() % 2 == 0;
                return repository.update("AAPL", stock -> allOrNothing ? stock.reserveAllOrNothing(5) : stock.reserveUpTo(5));
            }
        });

        long total = reserved.stream().mapToLong(Long::longValue).sum();
        assertThat(total).isLessThanOrEqualTo(100);
        assertThat(available("AAPL")).isEqualTo(100 - total).isGreaterThanOrEqualTo(0);
    }

    @Test
    void shouldKeepAvailableWithinZeroAndMaximumWhenReservationsAndReturnsInterleave() throws Exception {
        repository.update("AAPL", stock -> stock.reserveAllOrNothing(50));

        List<Long> results = concurrently(50, new Supplier<>() {
            private final AtomicInteger calls = new AtomicInteger();

            @Override
            public Long get() {
                if (calls.incrementAndGet() % 2 == 0) {
                    return repository.update("AAPL", stock -> stock.reserveAllOrNothing(1));
                }
                return repository.update("AAPL", stock -> {
                    stock.release(1);
                    return -1L;
                });
            }
        });

        long reservedMinusReturned = results.stream().mapToLong(Long::longValue).sum();
        assertThat(available("AAPL")).isEqualTo(50 - reservedMinusReturned).isBetween(0L, 100L);
    }

    @Test
    void shouldLeaveTheStoredUnitsUnchangedWhenTheChangeFails() {
        repository.update("AAPL", stock -> stock.reserveAllOrNothing(10));

        assertThatThrownBy(() -> repository.update("AAPL", stock -> {
            stock.release(11);
            return null;
        })).isInstanceOf(IllegalStateException.class);

        assertThat(available("AAPL")).isEqualTo(90);
    }

    @Test
    void shouldReturnACopyWhenLoaded() {
        StockAvailability loaded = repository.findByTicker("AAPL").orElseThrow();

        loaded.reserveAllOrNothing(40);

        assertThat(available("AAPL")).isEqualTo(100);
    }

    @Test
    void shouldIsolateTickersWhenOneChanges() {
        repository.update("AAPL", stock -> stock.reserveAllOrNothing(40));

        assertThat(available("MSFT")).isEqualTo(100);
    }

    @Test
    void shouldRejectTheUpdateWhenTheTickerHasNoAvailability() {
        assertThatThrownBy(() -> repository.update("GOVT", stock -> stock.reserveUpTo(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private long available(String ticker) {
        return repository.findByTicker(ticker).orElseThrow().availableUnits();
    }

    private static List<Long> concurrently(int tasks, Supplier<Long> task) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Long>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < tasks; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return task.get();
                }));
            }
            start.countDown();
            List<Long> results = new ArrayList<>();
            for (Future<Long> future : futures) {
                results.add(future.get(5, TimeUnit.SECONDS));
            }
            return results;
        }
    }
}
