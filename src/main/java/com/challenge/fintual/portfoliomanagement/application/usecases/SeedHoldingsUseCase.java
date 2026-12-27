package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.SeedHoldingsCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SeedHoldingsPort;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits.ReservationMode;
import com.challenge.fintual.portfoliomanagement.domain.Order;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientUnitsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import com.challenge.fintual.shared.domain.exceptions.DomainException;
import com.challenge.fintual.shared.domain.exceptions.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Assigns the startup seeding's holdings to a portfolio directly, without buy orders (NFR-008, FR-010;
 * architecture.md, "Dependencies").
 *
 * <p>Before the lock: every quantity is checked to be greater than 0, the portfolio is found (to learn its
 * account) and the tickers are checked against Market Data's catalog ({@code GOVT} is never a stock). Under the
 * investor's account lock, the same lock orders take because this also changes holdings (architecture.md,
 * "Thread safety"):
 * <ol>
 *   <li>each holding's units are reserved in Market Data, all or nothing ({@link ReservationMode#ALL_OR_NOTHING});</li>
 *   <li>if one cannot be reserved in full, the units already reserved for this command are given back and
 *       {@link InsufficientUnitsException} is thrown, so nothing is assigned and no unit stays reserved;</li>
 *   <li>otherwise the holdings are added and the portfolio is saved.</li>
 * </ol>
 * No price is fetched and the {@code GOVT} balance is never touched: the use case has no access to the price
 * or balance ports at all.
 *
 * <p>Logs one INFO line per seeded portfolio with its holdings, and one per rejection (NFR-007).
 */
@UseCase
public class SeedHoldingsUseCase implements SeedHoldingsPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(SeedHoldingsUseCase.class);

    private final PortfolioRepository portfolios;
    private final AccountLocks locks;
    private final StockUnits units;
    private final StockCatalog catalog;

    public SeedHoldingsUseCase(PortfolioRepository portfolios, AccountLocks locks, StockUnits units,
                               StockCatalog catalog) {
        this.portfolios = portfolios;
        this.locks = locks;
        this.units = units;
        this.catalog = catalog;
    }

    @Override
    public void seedHoldings(SeedHoldingsCommand command) {
        try {
            seed(command);
            LOGGER.info("Holdings seeded: portfolioId={}, holdings={}", command.portfolioId(), command.holdings());
        } catch (DomainException | NotFoundException rejection) {
            LOGGER.info("Holdings seeding rejected: portfolioId={}, holdings={}, reason={}",
                    command.portfolioId(), command.holdings(), rejection.getMessage());
            throw rejection;
        }
    }

    private void seed(SeedHoldingsCommand command) {
        command.holdings().values().forEach(Order::requirePositiveQuantity);
        UUID portfolioId = command.portfolioId();
        UUID accountId = load(portfolioId).accountId();
        Set<String> unknown = catalog.unknownOf(command.holdings().keySet());
        if (!unknown.isEmpty()) {
            throw new UnknownStockException(unknown);
        }
        locks.withLock(accountId, () -> {
            reserveAll(command.holdings());
            Portfolio portfolio = load(portfolioId);
            command.holdings().forEach(portfolio::addStocks);
            portfolios.save(portfolio);
            return null;
        });
    }

    /** Reserves every holding in full, or gives back what it reserved and throws. */
    private void reserveAll(Map<String, Long> holdings) {
        Map<String, Long> reserved = new LinkedHashMap<>();
        for (Map.Entry<String, Long> holding : holdings.entrySet()) {
            String ticker = holding.getKey();
            long quantity = holding.getValue();
            long got = units.reserve(ticker, quantity, ReservationMode.ALL_OR_NOTHING);
            if (got != quantity) {
                if (got > 0) {
                    reserved.put(ticker, got);
                }
                reserved.forEach(units::returnUnits);
                throw new InsufficientUnitsException(ticker, quantity, got);
            }
            reserved.put(ticker, got);
        }
    }

    private Portfolio load(UUID portfolioId) {
        return portfolios.findById(portfolioId).orElseThrow(() -> new PortfolioNotFoundException(portfolioId));
    }
}
