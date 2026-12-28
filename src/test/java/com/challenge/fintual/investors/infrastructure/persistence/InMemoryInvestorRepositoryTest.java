package com.challenge.fintual.investors.infrastructure.persistence;

import com.challenge.fintual.investors.domain.Investor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The in-memory investors (FR-001, FR-013, NFR-001): every saved investor is listed once, the listing is a
 * copy, and concurrent saves never give a partial or duplicated item (NFR-003; spec 002 research R4).
 * Concurrent tests have a timeout, so a deadlock fails.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class InMemoryInvestorRepositoryTest {

    private final InMemoryInvestorRepository repository = new InMemoryInvestorRepository();

    @Test
    void shouldReturnAnEmptyListWhenNoInvestorWasSaved() {
        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    void shouldReturnEverySavedInvestorOnceWhenSeveralWereSaved() {
        Investor ana = investor("Ana");
        Investor bruno = investor("Bruno");
        Investor carla = investor("Carla");
        repository.save(ana);
        repository.save(bruno);
        repository.save(carla);

        assertThat(repository.findAll()).containsExactlyInAnyOrder(ana, bruno, carla);
    }

    @Test
    void shouldFindTheInvestorByIdWhenSaved() {
        Investor ana = investor("Ana");
        repository.save(ana);

        assertThat(repository.findById(ana.id())).contains(ana);
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void shouldReturnAnUnmodifiableCopyWhenListed() {
        repository.save(investor("Ana"));
        List<Investor> listed = repository.findAll();

        repository.save(investor("Bruno"));

        assertThat(listed).hasSize(1);
        assertThatThrownBy(() -> listed.add(investor("Carla"))).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldListOnlyCompleteInvestorsOnceWhenSavesAndListingsRunConcurrently() throws Exception {
        int writers = 4;
        int savesPerWriter = 250;
        int readers = 4;
        int listingsPerReader = 200;
        CountDownLatch start = new CountDownLatch(1);
        ConcurrentLinkedQueue<Investor> saved = new ConcurrentLinkedQueue<>();
        List<Future<?>> tasks = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(writers + readers)) {
            for (int w = 0; w < writers; w++) {
                tasks.add(executor.submit(() -> {
                    start.await();
                    for (int i = 0; i < savesPerWriter; i++) {
                        Investor investor = investor("Investor " + i);
                        repository.save(investor);
                        saved.add(investor);
                    }
                    return null;
                }));
            }
            for (int r = 0; r < readers; r++) {
                tasks.add(executor.submit(() -> {
                    start.await();
                    for (int i = 0; i < listingsPerReader; i++) {
                        assertCompleteAndDistinct(repository.findAll());
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> task : tasks) {
                task.get();
            }
        }

        assertThat(repository.findAll()).hasSize(writers * savesPerWriter).containsExactlyInAnyOrderElementsOf(saved);
    }

    private static void assertCompleteAndDistinct(List<Investor> listed) {
        Set<UUID> ids = new HashSet<>();
        for (Investor investor : listed) {
            assertThat(investor.id()).isNotNull();
            assertThat(investor.name()).isNotBlank();
            assertThat(investor.accountId()).isNotNull();
            assertThat(investor.portfolioId()).isNotNull();
            assertThat(ids.add(investor.id())).as("investor %s listed twice", investor.id()).isTrue();
        }
    }

    private static Investor investor(String name) {
        return Investor.create(UUID.randomUUID(), name, UUID.randomUUID(), UUID.randomUUID());
    }
}
