package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksPort;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits;
import com.challenge.fintual.portfoliomanagement.domain.Order;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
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
 * Sells whole shares of a held stock at its current price, into the account's {@code GOVT} balance (FR-003,
 * FR-004, FR-005, FR-010). A sell is never limited by market availability: it always executes its whole
 * quantity, or is rejected and changes nothing.
 *
 * <p>Before the lock: the quantity is checked, the portfolio is found, the ticker is checked against the
 * catalog, and the holding is checked on that snapshot so an impossible sale is rejected without paying the
 * price latency. Then the current price is fetched (FR-006), outside the lock.
 *
 * <p>Under the investor's account lock, the research R7 "Sell sequence": the portfolio is loaded again and
 * {@link Portfolio#removeStocks} re-checks the holding (it may have shrunk meanwhile) and removes it at 0; the
 * portfolio is saved; the balance is increased by {@code quantity × price}, truncated; and the units are
 * returned to the market, which cannot fail for units bought before.
 *
 * <p>Logs one INFO line per processed order and one per rejection (NFR-007; research R12).
 */
@UseCase
public class SellStocksUseCase implements SellStocksPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(SellStocksUseCase.class);

    private final PortfolioRepository portfolios;
    private final AccountBalances balances;
    private final AccountLocks locks;
    private final CurrentPriceProvider prices;
    private final StockUnits units;
    private final StockCatalog catalog;

    public SellStocksUseCase(PortfolioRepository portfolios, AccountBalances balances, AccountLocks locks,
                             CurrentPriceProvider prices, StockUnits units, StockCatalog catalog) {
        this.portfolios = portfolios;
        this.balances = balances;
        this.locks = locks;
        this.prices = prices;
        this.units = units;
        this.catalog = catalog;
    }

    @Override
    public OrderResult sellStocks(SellStocksCommand command) {
        try {
            Order order = sell(command);
            LOGGER.info("Sell order processed: orderId={}, portfolioId={}, ticker={}, requested={}, executed={}, "
                            + "price={}, amount={}, status={}",
                    order.id(), order.portfolioId(), order.ticker(), order.requestedQuantity(),
                    order.executedQuantity(), order.price(), order.amount(), order.status());
            return OrderResults.of(order);
        } catch (DomainException | NotFoundException rejection) {
            LOGGER.info("Sell order rejected: portfolioId={}, ticker={}, quantity={}, reason={}",
                    command.portfolioId(), command.ticker(), command.quantity(), rejection.getMessage());
            throw rejection;
        }
    }

    private Order sell(SellStocksCommand command) {
        long quantity = Order.requirePositiveQuantity(command.quantity());
        UUID portfolioId = command.portfolioId();
        String ticker = command.ticker();
        Portfolio snapshot = load(portfolioId);
        Set<String> unknown = catalog.unknownOf(Set.of(ticker));
        if (!unknown.isEmpty()) {
            throw new UnknownStockException(unknown);
        }
        snapshot.requireHeld(ticker, quantity);
        BigDecimal price = prices.currentPrices(Set.of(ticker)).get(ticker);
        UUID accountId = snapshot.accountId();
        return locks.withLock(accountId, () -> {
            Portfolio portfolio = load(portfolioId);
            portfolio.removeStocks(ticker, quantity);
            portfolios.save(portfolio);
            balances.increase(accountId, Order.costOf(quantity, price));
            units.returnUnits(ticker, quantity);
            return Order.sell(portfolioId, ticker, quantity, price);
        });
    }

    private Portfolio load(UUID portfolioId) {
        return portfolios.findById(portfolioId).orElseThrow(() -> new PortfolioNotFoundException(portfolioId));
    }
}
