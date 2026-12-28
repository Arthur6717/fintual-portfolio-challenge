package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderSide;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderStatus;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientHoldingsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * FR-003, FR-004, FR-010: sells follow the research R7 "Sell sequence" under the account lock: remove the
 * holding, increase the {@code GOVT} balance, then return the units. The price is fetched before the lock.
 */
@ExtendWith(MockitoExtension.class)
class SellStocksUseCaseTest {

    private static final BigDecimal PRICE = new BigDecimal("120.00");

    @Mock
    private PortfolioRepository portfolios;
    @Mock
    private AccountBalances balances;
    @Mock
    private AccountLocks locks;
    @Mock
    private CurrentPriceProvider prices;
    @Mock
    private StockUnits units;
    @Mock
    private StockCatalog catalog;

    private final Portfolio portfolio = Portfolio.create(UUID.randomUUID());
    private final AtomicBoolean locked = new AtomicBoolean();

    private SellStocksUseCase useCase() {
        return new SellStocksUseCase(portfolios, balances, locks, prices, units, catalog);
    }

    @BeforeEach
    void portfolioHoldingFiveAapl() {
        portfolio.addStocks("AAPL", 5);
        lenient().when(portfolios.findById(portfolio.id())).thenAnswer(invocation -> Optional.of(portfolio.copy()));
        lenient().when(catalog.unknownOf(any())).thenReturn(Set.of());
        lenient().when(prices.currentPrices(Set.of("AAPL"))).thenReturn(Map.of("AAPL", PRICE));
        runActionsUnderLock();
    }

    @Test
    void shouldSellAndCreditTheBalanceAndReturnTheUnitsWhenSellingPartOfAHolding() {
        OrderResult result = useCase().sellStocks(new SellStocksCommand(portfolio.id(), "AAPL", 2));

        assertThat(result.side()).isEqualTo(OrderSide.SELL);
        assertThat(result.type()).isNull();
        assertThat(result.status()).isEqualTo(OrderStatus.FILLED);
        assertThat(result.requestedQuantity()).isEqualTo(2);
        assertThat(result.executedQuantity()).isEqualTo(2);
        assertThat(result.price()).isEqualTo(PRICE);
        assertThat(result.amount()).isEqualTo(new BigDecimal("240.00"));
        verify(balances).increase(portfolio.accountId(), new BigDecimal("240.00"));
        verify(units).returnUnits("AAPL", 2);
        assertThat(savedPortfolio().quantityOf("AAPL")).isEqualTo(3);
    }

    @Test
    void shouldRemoveTheHoldingWhenTheWholePositionIsSold() {
        useCase().sellStocks(new SellStocksCommand(portfolio.id(), "AAPL", 5));

        assertThat(savedPortfolio().holdings()).isEmpty();
    }

    @Test
    void shouldRejectAndChangeNothingWhenSellingMoreThanHeld() {
        assertThatThrownBy(() -> useCase().sellStocks(new SellStocksCommand(portfolio.id(), "AAPL", 6)))
                .isInstanceOf(InsufficientHoldingsException.class);
        verify(portfolios, never()).save(any());
        verifyNoInteractions(balances, units);
    }

    @Test
    void shouldRejectWithoutFetchingAPriceWhenTheTickerIsNotHeld() {
        assertThatThrownBy(() -> useCase().sellStocks(new SellStocksCommand(portfolio.id(), "MSFT", 1)))
                .isInstanceOf(InsufficientHoldingsException.class);
        verifyNoInteractions(prices, balances, units);
        verify(portfolios, never()).save(any());
    }

    @Test
    void shouldRejectUnderTheLockWhenTheHoldingShrankAfterThePriceWasFetched() {
        Portfolio sold = portfolio.copy();
        sold.removeStocks("AAPL", 4);
        when(portfolios.findById(portfolio.id()))
                .thenReturn(Optional.of(portfolio.copy()))
                .thenReturn(Optional.of(sold));

        assertThatThrownBy(() -> useCase().sellStocks(new SellStocksCommand(portfolio.id(), "AAPL", 2)))
                .isInstanceOf(InsufficientHoldingsException.class);
        verify(portfolios, never()).save(any());
        verifyNoInteractions(balances, units);
    }

    @Test
    void shouldRejectWhenTheTickerIsGovtOrUnknown() {
        when(catalog.unknownOf(Set.of("GOVT"))).thenReturn(Set.of("GOVT"));

        assertThatThrownBy(() -> useCase().sellStocks(new SellStocksCommand(portfolio.id(), "GOVT", 1)))
                .isInstanceOf(UnknownStockException.class);
        verifyNoInteractions(prices, balances, units);
    }

    @Test
    void shouldRejectWhenThePortfolioIsUnknownOrTheQuantityIsNotPositive() {
        UUID unknown = UUID.randomUUID();
        when(portfolios.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase().sellStocks(new SellStocksCommand(unknown, "AAPL", 1)))
                .isInstanceOf(PortfolioNotFoundException.class);
        assertThatThrownBy(() -> useCase().sellStocks(new SellStocksCommand(portfolio.id(), "AAPL", 0)))
                .isInstanceOf(InvalidOrderException.class);
        verifyNoInteractions(prices, balances, units);
    }

    @Test
    void shouldRemoveTheHoldingThenIncreaseTheBalanceThenReturnTheUnitsWhenSelling() {
        AtomicBoolean priceFetchedUnderLock = new AtomicBoolean();
        when(prices.currentPrices(Set.of("AAPL"))).thenAnswer(invocation -> {
            priceFetchedUnderLock.set(locked.get());
            return Map.of("AAPL", PRICE);
        });

        useCase().sellStocks(new SellStocksCommand(portfolio.id(), "AAPL", 2));

        InOrder order = inOrder(prices, locks, portfolios, balances, units);
        order.verify(prices).currentPrices(Set.of("AAPL"));
        order.verify(locks).withLock(eq(portfolio.accountId()), any());
        order.verify(portfolios).save(any());
        order.verify(balances).increase(portfolio.accountId(), new BigDecimal("240.00"));
        order.verify(units).returnUnits("AAPL", 2);
        assertThat(priceFetchedUnderLock).as("the price is never fetched under the lock").isFalse();
    }

    private Portfolio savedPortfolio() {
        ArgumentCaptor<Portfolio> saved = ArgumentCaptor.forClass(Portfolio.class);
        verify(portfolios).save(saved.capture());
        return saved.getValue();
    }

    /** Makes the mocked lock run each action, flagging while it does so. */
    @SuppressWarnings("unchecked")
    private void runActionsUnderLock() {
        lenient().when(locks.withLock(eq(portfolio.accountId()), any())).thenAnswer(invocation -> {
            locked.set(true);
            try {
                return ((Supplier<Object>) invocation.getArgument(1)).get();
            } finally {
                locked.set(false);
            }
        });
    }
}
