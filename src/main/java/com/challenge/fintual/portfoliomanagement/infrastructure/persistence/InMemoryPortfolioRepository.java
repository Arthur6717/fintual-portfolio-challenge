package com.challenge.fintual.portfoliomanagement.infrastructure.persistence;

import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * The portfolios, in memory (FR-003, NFR-001). Saves store a copy and loads return a copy, so a stored
 * portfolio is never changed in place and readers always get a complete snapshot (research R7). Writers are
 * serialized per account by {@code AccountLocks}; the {@link ConcurrentHashMap} keeps readers safe.
 */
@Repository
public class InMemoryPortfolioRepository implements PortfolioRepository {

    private final ConcurrentMap<UUID, Portfolio> portfolios = new ConcurrentHashMap<>();

    @Override
    public void save(Portfolio portfolio) {
        portfolios.put(portfolio.id(), portfolio.copy());
    }

    @Override
    public Optional<Portfolio> findById(UUID portfolioId) {
        return Optional.ofNullable(portfolios.get(portfolioId)).map(Portfolio::copy);
    }
}
