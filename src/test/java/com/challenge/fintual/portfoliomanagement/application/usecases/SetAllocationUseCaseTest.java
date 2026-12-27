package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.AllocationView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.WeightEntry;
import com.challenge.fintual.portfoliomanagement.application.ports.out.AccountLocks;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.StockCatalog;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.TargetAllocation;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InvalidAllocationException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.UnknownStockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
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
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * FR-011: an allocation is validated (shape in the domain, tickers against the catalog) and then replaces the
 * previous one as a whole, under the investor's account lock, without touching holdings or the balance.
 */
@ExtendWith(MockitoExtension.class)
class SetAllocationUseCaseTest {

    @Mock
    private PortfolioRepository portfolios;
    @Mock
    private AccountLocks locks;
    @Mock
    private StockCatalog catalog;

    private final Portfolio portfolio = Portfolio.create(UUID.randomUUID());
    private final AtomicBoolean locked = new AtomicBoolean();

    private SetAllocationUseCase useCase() {
        return new SetAllocationUseCase(portfolios, locks, catalog);
    }

    @BeforeEach
    void knownPortfolio() {
        portfolio.addStocks("MSFT", 3);
        portfolio.replaceAllocation(TargetAllocation.of(List.of(
                new TargetAllocation.Weight("MSFT", new BigDecimal("100")))));
        lenient().when(portfolios.findById(portfolio.id())).thenAnswer(invocation -> Optional.of(portfolio.copy()));
        lenient().when(locks.withLock(eq(portfolio.accountId()), any())).thenAnswer(invocation -> {
            locked.set(true);
            try {
                return ((Supplier<?>) invocation.getArgument(1)).get();
            } finally {
                locked.set(false);
            }
        });
    }

    @Test
    void shouldReplaceTheWholeAllocationAndKeepTheHoldingsWhenItIsValid() {
        when(catalog.unknownOf(Set.of("META", "AAPL"))).thenReturn(Set.of());
        AtomicBoolean savedUnderLock = new AtomicBoolean();
        doAnswer(invocation -> {
            savedUnderLock.set(locked.get());
            return null;
        }).when(portfolios).save(any());

        AllocationView view = useCase().setAllocation(command(entry("META", "40"), entry("AAPL", "60.00")));

        assertThat(view.portfolioId()).isEqualTo(portfolio.id());
        assertThat(view.weights()).containsExactly(
                new WeightEntry("META", new BigDecimal("40.00")), new WeightEntry("AAPL", new BigDecimal("60.00")));
        ArgumentCaptor<Portfolio> saved = ArgumentCaptor.forClass(Portfolio.class);
        verify(portfolios).save(saved.capture());
        assertThat(saved.getValue().requireAllocation().weights()).containsExactly(
                Map.entry("META", new BigDecimal("40.00")), Map.entry("AAPL", new BigDecimal("60.00")));
        assertThat(saved.getValue().quantityOf("MSFT")).isEqualTo(3);
        assertThat(savedUnderLock).as("the allocation is saved under the account lock").isTrue();
    }

    @Test
    void shouldRejectAndKeepThePreviousAllocationWhenATickerIsNotInTheCatalog() {
        when(catalog.unknownOf(Set.of("META", "NOPE"))).thenReturn(Set.of("NOPE"));

        assertThatThrownBy(() -> useCase().setAllocation(command(entry("META", "40"), entry("NOPE", "60"))))
                .isInstanceOf(UnknownStockException.class)
                .hasMessageContaining("NOPE");
        verify(portfolios, never()).save(any());
        verifyNoInteractions(locks);
    }

    @Test
    void shouldRejectWithoutCheckingTheCatalogWhenTheWeightsDoNotAddUpToHundred() {
        assertThatThrownBy(() -> useCase().setAllocation(command(entry("META", "40"), entry("AAPL", "59.99"))))
                .isInstanceOf(InvalidAllocationException.class);
        verifyNoInteractions(catalog, locks);
        verify(portfolios, never()).save(any());
    }

    @Test
    void shouldRejectWhenThePortfolioIsUnknown() {
        UUID unknown = UUID.randomUUID();
        when(portfolios.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase().setAllocation(
                new SetAllocationCommand(unknown, List.of(entry("AAPL", "100")))))
                .isInstanceOf(PortfolioNotFoundException.class);
        verifyNoInteractions(catalog, locks);
    }

    private SetAllocationCommand command(WeightEntry... weights) {
        return new SetAllocationCommand(portfolio.id(), List.of(weights));
    }

    private static WeightEntry entry(String ticker, String weight) {
        return new WeightEntry(ticker, new BigDecimal(weight));
    }
}
