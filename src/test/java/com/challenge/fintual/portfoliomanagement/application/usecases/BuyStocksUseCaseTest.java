package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderSide;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderStatus;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderType;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits.ReservationMode;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientFundsException;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * FR-004, FR-005, FR-010: buys follow the research R7 "Buy sequence". The price is fetched before the account
 * lock; under it the fillable quantity is computed, funds are checked against it, units are reserved and the
 * balance is decreased by what was reserved.
 */
@ExtendWith(MockitoExtension.class)
class BuyStocksUseCaseTest {

    private static final BigDecimal PRICE = new BigDecimal("100.00");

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

    private BuyStocksUseCase useCase() {
        return new BuyStocksUseCase(portfolios, balances, locks, prices, units, catalog);
    }

    @BeforeEach
    void knownPortfolioAndStock() {
        lenient().when(portfolios.findById(portfolio.id())).thenAnswer(invocation -> Optional.of(portfolio.copy()));
        lenient().when(catalog.unknownOf(Set.of("AAPL"))).thenReturn(Set.of());
        lenient().when(prices.currentPrices(Set.of("AAPL"))).thenReturn(Map.of("AAPL", PRICE));
        runActionsUnderLock();
    }

    @Test
    void shouldFillTheOrderWhenAFillOrKillBuyHasEnoughUnitsAndFunds() {
        when(units.available("AAPL")).thenReturn(100L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("1000.00"));
        when(units.reserve("AAPL", 5, ReservationMode.ALL_OR_NOTHING)).thenReturn(5L);

        OrderResult result = useCase().buyStocks(command(5, OrderType.FILL_OR_KILL));

        assertThat(result.status()).isEqualTo(OrderStatus.FILLED);
        assertThat(result.side()).isEqualTo(OrderSide.BUY);
        assertThat(result.type()).isEqualTo(OrderType.FILL_OR_KILL);
        assertThat(result.portfolioId()).isEqualTo(portfolio.id());
        assertThat(result.ticker()).isEqualTo("AAPL");
        assertThat(result.requestedQuantity()).isEqualTo(5);
        assertThat(result.executedQuantity()).isEqualTo(5);
        assertThat(result.price()).isEqualTo(PRICE);
        assertThat(result.amount()).isEqualTo(new BigDecimal("500.00"));
        assertThat(result.orderId()).isNotNull();
        verify(balances).decrease(portfolio.accountId(), new BigDecimal("500.00"));
        assertThat(savedPortfolio().quantityOf("AAPL")).isEqualTo(5);
    }

    @Test
    void shouldCancelAndChangeNothingWhenAFillOrKillBuyLacksUnits() {
        when(units.available("AAPL")).thenReturn(3L);

        OrderResult result = useCase().buyStocks(command(5, OrderType.FILL_OR_KILL));

        assertThat(result.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(result.executedQuantity()).isZero();
        assertThat(result.amount()).isEqualTo(new BigDecimal("0.00"));
        verify(units, never()).reserve(anyString(), anyLong(), any());
        verify(balances, never()).decrease(any(), any());
        verify(portfolios, never()).save(any());
    }

    @Test
    void shouldPartiallyFillWhenAnImmediateOrCancelBuyFindsFewerUnits() {
        when(units.available("AAPL")).thenReturn(3L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("1000.00"));
        when(units.reserve("AAPL", 3, ReservationMode.UP_TO)).thenReturn(3L);

        OrderResult result = useCase().buyStocks(command(5, OrderType.IMMEDIATE_OR_CANCEL));

        assertThat(result.status()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
        assertThat(result.requestedQuantity()).isEqualTo(5);
        assertThat(result.executedQuantity()).isEqualTo(3);
        assertThat(result.amount()).isEqualTo(new BigDecimal("300.00"));
        verify(balances).decrease(portfolio.accountId(), new BigDecimal("300.00"));
        assertThat(savedPortfolio().quantityOf("AAPL")).isEqualTo(3);
    }

    @Test
    void shouldCancelWhenAnImmediateOrCancelBuyFindsNoUnits() {
        when(units.available("AAPL")).thenReturn(0L);

        OrderResult result = useCase().buyStocks(command(5, OrderType.IMMEDIATE_OR_CANCEL));

        assertThat(result.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(result.executedQuantity()).isZero();
        verify(units, never()).reserve(anyString(), anyLong(), any());
        verifyNoInteractions(balances);
    }

    @Test
    void shouldCancelAndChargeNothingWhenTheUnitsAreGoneByTheTimeTheyAreReserved() {
        when(units.available("AAPL")).thenReturn(5L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("1000.00"));
        when(units.reserve("AAPL", 5, ReservationMode.UP_TO)).thenReturn(0L);

        OrderResult result = useCase().buyStocks(command(5, OrderType.IMMEDIATE_OR_CANCEL));

        assertThat(result.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(balances, never()).decrease(any(), any());
        verify(portfolios, never()).save(any());
    }

    @Test
    void shouldCheckFundsAgainstTheFillableQuantityWhenFewerUnitsAreAvailable() {
        when(units.available("AAPL")).thenReturn(3L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("300.00"));
        when(units.reserve("AAPL", 3, ReservationMode.UP_TO)).thenReturn(3L);

        OrderResult result = useCase().buyStocks(command(5, OrderType.IMMEDIATE_OR_CANCEL));

        assertThat(result.status()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
        assertThat(result.executedQuantity()).isEqualTo(3);
    }

    @Test
    void shouldRejectAndChangeNothingWhenTheFundsDoNotCoverTheFillableQuantity() {
        when(units.available("AAPL")).thenReturn(3L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("250.00"));

        assertThatThrownBy(() -> useCase().buyStocks(command(5, OrderType.IMMEDIATE_OR_CANCEL)))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("300.00")
                .hasMessageContaining("250.00");
        verify(units, never()).reserve(anyString(), anyLong(), any());
        verify(balances, never()).decrease(any(), any());
        verify(portfolios, never()).save(any());
    }

    @Test
    void shouldRejectWithoutFetchingAPriceWhenTheTickerIsGovtOrUnknown() {
        when(catalog.unknownOf(Set.of("GOVT"))).thenReturn(Set.of("GOVT"));
        when(catalog.unknownOf(Set.of("NOPE"))).thenReturn(Set.of("NOPE"));

        assertThatThrownBy(() -> useCase().buyStocks(
                new BuyStocksCommand(portfolio.id(), "GOVT", 5, OrderType.FILL_OR_KILL)))
                .isInstanceOf(UnknownStockException.class)
                .hasMessageContaining("GOVT");
        assertThatThrownBy(() -> useCase().buyStocks(
                new BuyStocksCommand(portfolio.id(), "NOPE", 5, OrderType.IMMEDIATE_OR_CANCEL)))
                .isInstanceOf(UnknownStockException.class)
                .satisfies(e -> assertThat(((UnknownStockException) e).tickers()).containsExactly("NOPE"));
        verifyNoInteractions(prices, units, balances);
        verify(locks, never()).withLock(any(), any());
    }

    @Test
    void shouldRejectWhenThePortfolioIsUnknown() {
        UUID unknown = UUID.randomUUID();
        when(portfolios.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase().buyStocks(new BuyStocksCommand(unknown, "AAPL", 5, OrderType.FILL_OR_KILL)))
                .isInstanceOf(PortfolioNotFoundException.class);
        verifyNoInteractions(prices, units, balances);
    }

    @Test
    void shouldRejectWhenTheQuantityIsNotPositive() {
        assertThatThrownBy(() -> useCase().buyStocks(command(0, OrderType.FILL_OR_KILL)))
                .isInstanceOf(InvalidOrderException.class);
        assertThatThrownBy(() -> useCase().buyStocks(command(-3, OrderType.IMMEDIATE_OR_CANCEL)))
                .isInstanceOf(InvalidOrderException.class);
        verifyNoInteractions(prices, units, balances);
    }

    @Test
    void shouldFetchThePriceBeforeTakingTheAccountLockWhenBuying() {
        when(units.available("AAPL")).thenReturn(100L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("1000.00"));
        when(units.reserve("AAPL", 5, ReservationMode.ALL_OR_NOTHING)).thenReturn(5L);
        AtomicBoolean priceFetchedUnderLock = new AtomicBoolean();
        when(prices.currentPrices(Set.of("AAPL"))).thenAnswer(invocation -> {
            priceFetchedUnderLock.set(locked.get());
            return Map.of("AAPL", PRICE);
        });

        useCase().buyStocks(command(5, OrderType.FILL_OR_KILL));

        InOrder order = inOrder(prices, locks, units, balances, portfolios);
        order.verify(prices).currentPrices(Set.of("AAPL"));
        order.verify(locks).withLock(eq(portfolio.accountId()), any());
        order.verify(units).available("AAPL");
        order.verify(balances).balanceOf(portfolio.accountId());
        order.verify(units).reserve("AAPL", 5, ReservationMode.ALL_OR_NOTHING);
        order.verify(balances).decrease(portfolio.accountId(), new BigDecimal("500.00"));
        order.verify(portfolios).save(any());
        assertThat(priceFetchedUnderLock).as("the price is never fetched under the lock").isFalse();
    }

    @Test
    void shouldDecreaseTheBalanceByTheReservedUnitsTimesThePriceTruncatedWhenThePriceHasMoreDecimals() {
        when(prices.currentPrices(Set.of("AAPL"))).thenReturn(Map.of("AAPL", new BigDecimal("33.339")));
        when(units.available("AAPL")).thenReturn(2L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("1000.00"));
        when(units.reserve("AAPL", 2, ReservationMode.UP_TO)).thenReturn(2L);

        OrderResult result = useCase().buyStocks(command(3, OrderType.IMMEDIATE_OR_CANCEL));

        verify(balances).decrease(portfolio.accountId(), new BigDecimal("66.67"));
        assertThat(result.amount()).isEqualTo(new BigDecimal("66.67"));
    }

    @Test
    void shouldReturnTheReservedUnitsWhenTheBalanceDecreaseUnexpectedlyFails() {
        when(units.available("AAPL")).thenReturn(100L);
        when(balances.balanceOf(portfolio.accountId())).thenReturn(new BigDecimal("1000.00"));
        when(units.reserve("AAPL", 5, ReservationMode.ALL_OR_NOTHING)).thenReturn(5L);
        doThrow(new IllegalStateException("boom")).when(balances).decrease(any(), any());

        assertThatThrownBy(() -> useCase().buyStocks(command(5, OrderType.FILL_OR_KILL)))
                .isInstanceOf(IllegalStateException.class);
        verify(units).returnUnits("AAPL", 5);
        verify(portfolios, never()).save(any());
    }

    private BuyStocksCommand command(long quantity, OrderType type) {
        return new BuyStocksCommand(portfolio.id(), "AAPL", quantity, type);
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
