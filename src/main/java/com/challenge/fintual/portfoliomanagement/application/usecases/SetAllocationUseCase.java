package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.AllocationView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.WeightEntry;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.TargetAllocation;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import com.challenge.fintual.shared.domain.exceptions.DomainException;
import com.challenge.fintual.shared.domain.exceptions.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.UUID;

/**
 * Sets or replaces, as a whole, the target allocation of a portfolio (FR-011).
 *
 * <p>Before the lock: the portfolio is found, the weights are checked by the domain ({@link TargetAllocation}:
 * non-empty, each &gt; 0 with at most two decimals, adding up to 100.00, no {@code GOVT}, no ticker twice), and
 * the tickers are checked against Market Data's catalog. Under the investor's account lock the portfolio is
 * loaded again, its allocation replaced and the portfolio saved, so the change never interleaves with an order
 * on the same account (research R7). Holdings and the {@code GOVT} balance never change. A rejection leaves the
 * previous allocation in force, and a concurrent rebalance sees either the old or the new allocation as a whole,
 * since it reads a stored copy (spec, "Edge Cases").
 *
 * <p>Logs one INFO line per allocation set and one per rejection (NFR-007).
 */
@UseCase
public class SetAllocationUseCase implements SetAllocationPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(SetAllocationUseCase.class);

    private final PortfolioRepository portfolios;
    private final AccountLocks locks;
    private final StockCatalog catalog;

    public SetAllocationUseCase(PortfolioRepository portfolios, AccountLocks locks, StockCatalog catalog) {
        this.portfolios = portfolios;
        this.locks = locks;
        this.catalog = catalog;
    }

    @Override
    public AllocationView setAllocation(SetAllocationCommand command) {
        try {
            AllocationView view = set(command);
            LOGGER.info("Allocation set: portfolioId={}, weights={}", view.portfolioId(), view.weights().size());
            return view;
        } catch (DomainException | NotFoundException rejection) {
            LOGGER.info("Allocation rejected: portfolioId={}, weights={}, reason={}",
                    command.portfolioId(), command.weights().size(), rejection.getMessage());
            throw rejection;
        }
    }

    private AllocationView set(SetAllocationCommand command) {
        UUID portfolioId = command.portfolioId();
        UUID accountId = load(portfolioId).accountId();
        TargetAllocation allocation = TargetAllocation.of(command.weights().stream()
                .map(entry -> entry == null ? null : new TargetAllocation.Weight(entry.ticker(), entry.weight()))
                .toList());
        Set<String> unknown = catalog.unknownOf(allocation.tickers());
        if (!unknown.isEmpty()) {
            throw new UnknownStockException(unknown);
        }
        locks.withLock(accountId, () -> {
            Portfolio portfolio = load(portfolioId);
            portfolio.replaceAllocation(allocation);
            portfolios.save(portfolio);
            return null;
        });
        return new AllocationView(portfolioId, allocation.weights().entrySet().stream()
                .map(weight -> new WeightEntry(weight.getKey(), weight.getValue()))
                .toList());
    }

    private Portfolio load(UUID portfolioId) {
        return portfolios.findById(portfolioId).orElseThrow(() -> new PortfolioNotFoundException(portfolioId));
    }
}
