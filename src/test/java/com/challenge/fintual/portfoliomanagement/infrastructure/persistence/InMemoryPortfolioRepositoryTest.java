package com.challenge.fintual.portfoliomanagement.infrastructure.persistence;

import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Research R7: the repository stores and returns copies, so readers always see a consistent snapshot. */
class InMemoryPortfolioRepositoryTest {

    private final InMemoryPortfolioRepository repository = new InMemoryPortfolioRepository();

    @Test
    void shouldFindThePortfolioWhenSaved() {
        Portfolio portfolio = Portfolio.create(UUID.randomUUID());

        repository.save(portfolio);

        assertThat(repository.findById(portfolio.id())).hasValueSatisfying(found -> {
            assertThat(found).isNotSameAs(portfolio);
            assertThat(found.id()).isEqualTo(portfolio.id());
            assertThat(found.accountId()).isEqualTo(portfolio.accountId());
            assertThat(found.holdings()).isEmpty();
        });
    }

    @Test
    void shouldReturnADifferentCopyWhenLoadedTwice() {
        Portfolio portfolio = Portfolio.create(UUID.randomUUID());
        repository.save(portfolio);

        assertThat(repository.findById(portfolio.id()).orElseThrow())
                .isNotSameAs(repository.findById(portfolio.id()).orElseThrow());
    }

    @Test
    void shouldReturnEmptyWhenThePortfolioIsUnknown() {
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }
}
