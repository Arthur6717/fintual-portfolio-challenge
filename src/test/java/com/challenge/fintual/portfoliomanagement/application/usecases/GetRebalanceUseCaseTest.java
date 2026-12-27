package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.DropLevel;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetRebalanceQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceAction;
import com.challenge.fintual.portfoliomanagement.application.ports.in.RebalanceView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SuggestionView;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.LastClosePriceProvider;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.application.ports.out.RebalanceSettings;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import com.challenge.fintual.portfoliomanagement.domain.RebalanceThresholds;
import com.challenge.fintual.portfoliomanagement.domain.TargetAllocation;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.AllocationNotDefinedException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.PortfolioNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * FR-007, FR-011: the rebalance reads a snapshot, requires an allocation, asks for current prices and last
 * closes once each for the tickers held or allocated, and never changes anything.
 */
@ExtendWith(MockitoExtension.class)
class GetRebalanceUseCaseTest {

    @Mock
    private PortfolioRepository portfolios;
    @Mock
    private CurrentPriceProvider currentPrices;
    @Mock
    private LastClosePriceProvider lastCloses;
    @Mock
    private RebalanceSettings settings;

    private final Portfolio portfolio = Portfolio.create(UUID.randomUUID());

    private GetRebalanceUseCase useCase() {
        return new GetRebalanceUseCase(portfolios, currentPrices, lastCloses, settings);
    }

    @BeforeEach
    void knownPortfolioAndDefaultThresholds() {
        lenient().when(portfolios.findById(portfolio.id())).thenAnswer(invocation -> Optional.of(portfolio.copy()));
        lenient().when(settings.thresholds()).thenReturn(new RebalanceThresholds(new BigDecimal("5.00"),
                new BigDecimal("7.00"), new BigDecimal("13.00"), new BigDecimal("20.00")));
    }

    @Test
    void shouldReportTheSuggestionsWhenThePortfolioHasHoldingsAndAnAllocation() {
        portfolio.addStocks("AAPL", 10);
        allocate("AAPL", "50", "META", "50");
        when(currentPrices.currentPrices(Set.of("AAPL", "META")))
                .thenReturn(Map.of("AAPL", new BigDecimal("100.00"), "META", new BigDecimal("50.00")));
        when(lastCloses.lastCloses(Set.of("AAPL", "META")))
                .thenReturn(Map.of("AAPL", new BigDecimal("100.00"), "META", new BigDecimal("50.00")));

        RebalanceView view = useCase().getRebalance(new GetRebalanceQuery(portfolio.id()));

        assertThat(view.portfolioId()).isEqualTo(portfolio.id());
        assertThat(view.investedValue()).isEqualTo(new BigDecimal("1000.00"));
        assertThat(view.suggestions()).containsExactly(
                new SuggestionView("AAPL", RebalanceAction.SELL, 5, new BigDecimal("500.00"),
                        new BigDecimal("0.00"), DropLevel.NORMAL),
                new SuggestionView("META", RebalanceAction.BUY, 10, new BigDecimal("500.00"),
                        new BigDecimal("0.00"), DropLevel.NORMAL));
    }

    @Test
    void shouldRequestEachPriceKindOnceForTheTickersHeldOrAllocatedAndChangeNothing() {
        portfolio.addStocks("AAPL", 10);
        portfolio.addStocks("MSFT", 2);
        allocate("AAPL", "50", "META", "50");
        Set<String> tickers = Set.of("AAPL", "META", "MSFT");
        Map<String, BigDecimal> prices = Map.of("AAPL", new BigDecimal("100.00"), "META", new BigDecimal("50.00"),
                "MSFT", new BigDecimal("10.00"));
        when(currentPrices.currentPrices(tickers)).thenReturn(prices);
        when(lastCloses.lastCloses(tickers)).thenReturn(prices);

        useCase().getRebalance(new GetRebalanceQuery(portfolio.id()));

        verify(currentPrices).currentPrices(tickers);
        verify(lastCloses).lastCloses(tickers);
        verify(portfolios, never()).save(any());
    }

    @Test
    void shouldReportNothingWithoutAskingForPricesWhenThePortfolioHoldsNothing() {
        allocate("AAPL", "100");

        RebalanceView view = useCase().getRebalance(new GetRebalanceQuery(portfolio.id()));

        assertThat(view.investedValue()).isEqualTo(new BigDecimal("0.00"));
        assertThat(view.suggestions()).isEmpty();
        verifyNoInteractions(currentPrices, lastCloses);
    }

    @Test
    void shouldRejectTheRebalanceWhenThePortfolioHasNoAllocation() {
        portfolio.addStocks("AAPL", 10);

        assertThatThrownBy(() -> useCase().getRebalance(new GetRebalanceQuery(portfolio.id())))
                .isInstanceOf(AllocationNotDefinedException.class);
        verifyNoInteractions(currentPrices, lastCloses);
    }

    @Test
    void shouldRejectTheRebalanceWhenThePortfolioIsUnknown() {
        UUID unknown = UUID.randomUUID();
        when(portfolios.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase().getRebalance(new GetRebalanceQuery(unknown)))
                .isInstanceOf(PortfolioNotFoundException.class);
        verifyNoInteractions(currentPrices, lastCloses);
    }

    private void allocate(String... tickersAndWeights) {
        List<TargetAllocation.Weight> weights = new ArrayList<>();
        for (int i = 0; i < tickersAndWeights.length; i += 2) {
            weights.add(new TargetAllocation.Weight(tickersAndWeights[i], new BigDecimal(tickersAndWeights[i + 1])));
        }
        portfolio.replaceAllocation(TargetAllocation.of(weights));
    }
}
