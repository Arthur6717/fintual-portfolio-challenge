package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits.ReservationMode;
import com.challenge.fintual.portfoliomanagement.domain.Order;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientFundsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import com.challenge.fintual.shared.domain.exceptions.DomainException;
import com.challenge.fintual.shared.domain.exceptions.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/**
 * Buys whole shares with the account's {@code GOVT} balance, FILL_OR_KILL or IMMEDIATE_OR_CANCEL (FR-004,
 * clarified 2026-12-26; FR-005, FR-010).
 *
 * <p>Before the lock: the quantity is checked, the portfolio is found (to learn its account), the ticker is
 * checked against the catalog ({@code GOVT} is never a stock) and the current price is fetched, so its latency
 * is never paid while holding the lock (FR-006; architecture.md, "Thread safety").
 *
 * <p>Under the investor's account lock, the research R7 "Buy sequence":
 * <ol>
 *   <li>read the units available;</li>
 *   <li>compute the fillable quantity ({@link Order#fillableQuantity});</li>
 *   <li>if it is 0, the order is CANCELLED and nothing changes;</li>
 *   <li>check the balance against {@code fillable × price}; if it is short, reject with
 *       {@link InsufficientFundsException} and change nothing (not reduced to what the funds would cover);</li>
 *   <li>reserve the units (all or nothing for FILL_OR_KILL, up to the fillable quantity for
 *       IMMEDIATE_OR_CANCEL); if none could be reserved (another account took them meanwhile), CANCELLED;</li>
 *   <li>decrease the balance by {@code reserved × price}, truncated (FR-005);</li>
 *   <li>add the holding and save the portfolio.</li>
 * </ol>
 * Step 6 cannot fail in practice: the lock excludes every other buy of the account and deposits only add. If it
 * ever did, the reserved units are given back before the error propagates, so no unit stays reserved without
 * being paid for (testing.md, "Mandatory cases").
 *
 * <p>Logs one INFO line per processed order and one per rejection, with ids, ticker and quantities, never the
 * full request (NFR-007; research R12).
 */
@UseCase
public class BuyStocksUseCase implements BuyStocksPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(BuyStocksUseCase.class);

    private final PortfolioRepository portfolios;
    private final AccountBalances balances;
    private final AccountLocks locks;
    private final CurrentPriceProvider prices;
    private final StockUnits units;
    private final StockCatalog catalog;

    public BuyStocksUseCase(PortfolioRepository portfolios, AccountBalances balances, AccountLocks locks,
                            CurrentPriceProvider prices, StockUnits units, StockCatalog catalog) {
        this.portfolios = portfolios;
        this.balances = balances;
        this.locks = locks;
        this.prices = prices;
        this.units = units;
        this.catalog = catalog;
    }

    @Override
    public OrderResult buyStocks(BuyStocksCommand command) {
        try {
            Order order = buy(command);
            LOGGER.info("Buy order processed: orderId={}, portfolioId={}, type={}, ticker={}, requested={}, "
                            + "executed={}, price={}, amount={}, status={}",
                    order.id(), order.portfolioId(), order.type(), order.ticker(), order.requestedQuantity(),
                    order.executedQuantity(), order.price(), order.amount(), order.status());
            return OrderResults.of(order);
        } catch (DomainException | NotFoundException rejection) {
            LOGGER.info("Buy order rejected: portfolioId={}, type={}, ticker={}, quantity={}, reason={}",
                    command.portfolioId(), command.type(), command.ticker(), command.quantity(),
                    rejection.getMessage());
            throw rejection;
        }
    }

    private Order buy(BuyStocksCommand command) {
        Order.requirePositiveQuantity(command.quantity());
        UUID portfolioId = command.portfolioId();
        UUID accountId = load(portfolioId).accountId();
        String ticker = command.ticker();
        Set<String> unknown = catalog.unknownOf(Set.of(ticker));
        if (!unknown.isEmpty()) {
            throw new UnknownStockException(unknown);
        }
        BigDecimal price = prices.currentPrices(Set.of(ticker)).get(ticker);
        Order.Type type = Order.Type.valueOf(command.type().name());
        return locks.withLock(accountId, () -> buyUnderLock(portfolioId, accountId, type, ticker,
                command.quantity(), price));
    }

    private Order buyUnderLock(UUID portfolioId, UUID accountId, Order.Type type, String ticker, long requested,
                               BigDecimal price) {
        long fillable = Order.fillableQuantity(type, requested, units.available(ticker));
        if (fillable == 0) {
            return Order.buy(portfolioId, type, ticker, requested, 0, price);
        }
        BigDecimal cost = Order.costOf(fillable, price);
        BigDecimal balance = balances.balanceOf(accountId);
        if (balance.compareTo(cost) < 0) {
            throw new InsufficientFundsException(accountId, cost, balance);
        }
        ReservationMode mode = type == Order.Type.FILL_OR_KILL
                ? ReservationMode.ALL_OR_NOTHING
                : ReservationMode.UP_TO;
        long reserved = units.reserve(ticker, fillable, mode);
        if (reserved == 0) {
            return Order.buy(portfolioId, type, ticker, requested, 0, price);
        }
        payFor(accountId, ticker, reserved, price);
        Portfolio portfolio = load(portfolioId);
        portfolio.addStocks(ticker, reserved);
        portfolios.save(portfolio);
        return Order.buy(portfolioId, type, ticker, requested, reserved, price);
    }

    /** Decreases the balance by the reserved units' cost; on an unexpected failure, gives the units back. */
    private void payFor(UUID accountId, String ticker, long reserved, BigDecimal price) {
        try {
            balances.decrease(accountId, Order.costOf(reserved, price));
        } catch (RuntimeException failure) {
            units.returnUnits(ticker, reserved);
            LOGGER.error("Balance decrease failed after reserving units; units returned: accountId={}, "
                    + "ticker={}, quantity={}", accountId, ticker, reserved);
            throw failure;
        }
    }

    private Portfolio load(UUID portfolioId) {
        return portfolios.findById(portfolioId).orElseThrow(() -> new PortfolioNotFoundException(portfolioId));
    }
}
