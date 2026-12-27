package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.SeedHoldingsCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountBalances;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.LastClosePriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockUnits.ReservationMode;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientUnitsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidOrderException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * NFR-008, FR-010: the seeding assigns holdings directly. Under the investor's account lock it reserves each
 * holding's units all or nothing and adds them to the portfolio, with no price and no balance change.
 */
@ExtendWith(MockitoExtension.class)
class SeedHoldingsUseCaseTest {

    @Mock
    private PortfolioRepository portfolios;
    @Mock
    private AccountLocks locks;
    @Mock
    private StockUnits units;
    @Mock
    private StockCatalog catalog;

    private final Portfolio portfolio = Portfolio.create(UUID.randomUUID());
    private final AtomicBoolean locked = new AtomicBoolean();

    private SeedHoldingsUseCase useCase() {
        return new SeedHoldingsUseCase(portfolios, locks, units, catalog);
    }

    @BeforeEach
    void knownPortfolioAndStocks() {
        lenient().when(portfolios.findById(portfolio.id())).thenAnswer(invocation -> Optional.of(portfolio.copy()));
        lenient().when(catalog.unknownOf(any())).thenReturn(Set.of());
        runActionsUnderLock();
    }

    @Test
    void shouldReserveEachHoldingAllOrNothingAndAddItWhenUnitsAreAvailable() {
        when(units.reserve("AAPL", 3, ReservationMode.ALL_OR_NOTHING)).thenReturn(3L);
        when(units.reserve("MSFT", 5, ReservationMode.ALL_OR_NOTHING)).thenReturn(5L);

        useCase().seedHoldings(command(Map.of("AAPL", 3L, "MSFT", 5L)));

        Portfolio saved = savedPortfolio();
        assertThat(saved.quantityOf("AAPL")).isEqualTo(3);
        assertThat(saved.quantityOf("MSFT")).isEqualTo(5);
        verify(units, never()).reserve(anyString(), anyLong(), eq(ReservationMode.UP_TO));
    }

    @Test
    void shouldReserveAndSaveUnderTheAccountLockWhenSeeding() {
        when(units.reserve("AAPL", 3, ReservationMode.ALL_OR_NOTHING)).thenAnswer(invocation -> {
            assertThat(locked).as("reserving under the account lock").isTrue();
            return 3L;
        });
        lenient().doAnswer(invocation -> {
            assertThat(locked).as("saving under the account lock").isTrue();
            return null;
        }).when(portfolios).save(any());

        useCase().seedHoldings(command(Map.of("AAPL", 3L)));

        verify(locks).withLock(eq(portfolio.accountId()), any());
        verify(portfolios).save(any());
    }

    @Test
    void shouldNeitherFetchPricesNorTouchBalancesWhenSeeding() {
        // It cannot: none of those ports reaches the use case (NFR-008).
        Set<Class<?>> dependencies = Arrays.stream(SeedHoldingsUseCase.class.getConstructors())
                .map(Constructor::getParameterTypes)
                .flatMap(Arrays::stream)
                .collect(Collectors.toSet());

        assertThat(dependencies).doesNotContain(CurrentPriceProvider.class, LastClosePriceProvider.class,
                AccountBalances.class);
    }

    @Test
    void shouldThrowAndReturnEarlierReservationsWhenAReservationFails() {
        Map<String, Long> holdings = new LinkedHashMap<>();
        holdings.put("AAPL", 3L);
        holdings.put("MSFT", 5L);
        when(units.reserve("AAPL", 3, ReservationMode.ALL_OR_NOTHING)).thenReturn(3L);
        when(units.reserve("MSFT", 5, ReservationMode.ALL_OR_NOTHING)).thenReturn(0L);

        assertThatThrownBy(() -> useCase().seedHoldings(command(holdings)))
                .isInstanceOf(InsufficientUnitsException.class)
                .hasMessageContaining("MSFT");

        verify(units).returnUnits("AAPL", 3);
        verify(units, never()).returnUnits(eq("MSFT"), anyLong());
        verify(portfolios, never()).save(any());
    }

    @Test
    void shouldRejectWithoutReservingWhenATickerIsUnknown() {
        when(catalog.unknownOf(Set.of("AAPL", "GOVT"))).thenReturn(Set.of("GOVT"));

        assertThatThrownBy(() -> useCase().seedHoldings(command(Map.of("AAPL", 3L, "GOVT", 1L))))
                .isInstanceOf(UnknownStockException.class);

        verifyNoInteractions(units, locks);
    }

    @Test
    void shouldRejectWithoutReservingWhenAQuantityIsNotPositive() {
        assertThatThrownBy(() -> useCase().seedHoldings(command(Map.of("AAPL", 0L))))
                .isInstanceOf(InvalidOrderException.class);

        verifyNoInteractions(units, locks);
    }

    @Test
    void shouldRejectWhenThePortfolioDoesNotExist() {
        UUID unknown = UUID.randomUUID();
        when(portfolios.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase().seedHoldings(new SeedHoldingsCommand(unknown, Map.of("AAPL", 1L))))
                .isInstanceOf(PortfolioNotFoundException.class);

        verifyNoInteractions(units, locks);
    }

    @Test
    void shouldKeepTheHoldingsInTheGivenOrderWhenTheCommandIsBuilt() {
        Map<String, Long> holdings = new LinkedHashMap<>();
        holdings.put("MSFT", 1L);
        holdings.put("AAPL", 2L);

        SeedHoldingsCommand command = command(holdings);
        holdings.put("NVDA", 3L);

        assertThat(command.holdings().keySet()).containsExactly("MSFT", "AAPL");
    }

    private SeedHoldingsCommand command(Map<String, Long> holdings) {
        return new SeedHoldingsCommand(portfolio.id(), holdings);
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
