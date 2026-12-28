package com.challenge.fintual.portfoliomanagement.application.ports.out;

import com.challenge.fintual.portfoliomanagement.domain.Portfolio;

import java.util.Optional;
import java.util.UUID;

/**
 * The portfolios (FR-003). Implementations store and return copies, so readers always see a complete,
 * consistent snapshot and stored portfolios are never changed in place (research R7). Changes are made under
 * the investor's account lock ({@link AccountLocks}).
 */
public interface PortfolioRepository {

    /** Stores the portfolio, replacing any previous version with the same id. */
    void save(Portfolio portfolio);

    /** A copy of the portfolio, or empty when it does not exist. */
    Optional<Portfolio> findById(UUID portfolioId);
}
