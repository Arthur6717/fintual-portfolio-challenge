package com.challenge.fintual.entrypoints.jobs;

import com.challenge.fintual.entrypoints.jobs.StartupDataSeeder.SeededInvestor;
import com.challenge.fintual.entrypoints.jobs.config.SeedingProperties;
import com.challenge.fintual.investors.application.ports.in.CreateInvestorCommand;
import com.challenge.fintual.investors.application.ports.in.CreateInvestorPort;
import com.challenge.fintual.investors.application.ports.in.CreatedInvestor;
import com.challenge.fintual.marketdata.application.ports.in.Availability;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityPort;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import com.challenge.fintual.marketdata.application.ports.in.ListStocksPort;
import com.challenge.fintual.marketdata.application.ports.in.StockAvailabilities;
import com.challenge.fintual.marketdata.application.ports.in.StockList;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SeedHoldingsCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SeedHoldingsPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.WeightEntry;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientUnitsException;
import com.challenge.fintual.shared.infrastructure.config.SimulationProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * NFR-008, NFR-009, SC-007 and research R11: the startup seeding creates the configured investors through the
 * inbound ports only, with balances, holdings and allocations drawn from the seeding stream, and fails before
 * creating anything when the configuration could need more units of a stock than exist.
 */
@ExtendWith(MockitoExtension.class)
class StartupDataSeederTest {

    private static final long MAX_UNITS = 100;
    private static final List<String> CATALOG = IntStream.rangeClosed(1, 20)
            .mapToObj(i -> String.format("T%02d", i))
            .toList();
    private static final SeedingProperties DEFAULTS = properties(10, 5);

    @Mock
    private CreateInvestorPort createInvestor;
    @Mock
    private SeedHoldingsPort seedHoldings;
    @Mock
    private SetAllocationPort setAllocation;
    @Mock
    private ListStocksPort listStocks;
    @Mock
    private GetStockAvailabilityPort getStockAvailability;

    @BeforeEach
    void marketAndInvestors() {
        // doReturn/doAnswer, so stubbing again in run(...) never calls the previous answer.
        lenient().doReturn(new StockList(CATALOG)).when(listStocks).listStocks(any());
        lenient().doAnswer(invocation -> {
            Set<String> tickers = invocation.<GetStockAvailabilityQuery>getArgument(0).tickers();
            return new StockAvailabilities(tickers.stream().collect(Collectors.toMap(Function.identity(),
                    ticker -> new Availability(MAX_UNITS, MAX_UNITS))));
        }).when(getStockAvailability).getStockAvailability(any());
        lenient().doAnswer(invocation -> new CreatedInvestor(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()))
                .when(createInvestor).createInvestor(any());
    }

    @Test
    void shouldCreateTheConfiguredInvestorsWhenTheApplicationStarts() {
        StartupDataSeeder seeder = run(DEFAULTS, 42L);

        ArgumentCaptor<CreateInvestorCommand> created = ArgumentCaptor.forClass(CreateInvestorCommand.class);
        verify(createInvestor, times(10)).createInvestor(created.capture());
        assertThat(created.getAllValues()).extracting(CreateInvestorCommand::name)
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 10).mapToObj(i -> "Seeded investor " + i)
                        .toList());
        assertThat(seeder.seededInvestors()).hasSize(10);
        verify(seedHoldings, times(10)).seedHoldings(any());
        verify(setAllocation, times(10)).setAllocation(any());
    }

    @Test
    void shouldDrawBalancesWithinTheRangeWithTwoDecimalsWhenSeeding() {
        StartupDataSeeder seeder = run(DEFAULTS, 42L);

        assertThat(seeder.seededInvestors()).allSatisfy(investor -> {
            assertThat(investor.initialBalance().scale()).isEqualTo(2);
            assertThat(investor.initialBalance())
                    .isBetween(new BigDecimal("10000.00"), new BigDecimal("100000.00"));
        });
        ArgumentCaptor<CreateInvestorCommand> created = ArgumentCaptor.forClass(CreateInvestorCommand.class);
        verify(createInvestor, times(10)).createInvestor(created.capture());
        assertThat(created.getAllValues()).extracting(CreateInvestorCommand::initialBalance)
                .containsExactlyElementsOf(seeder.seededInvestors().stream()
                        .map(SeededInvestor::initialBalance).toList());
    }

    @Test
    void shouldAssignTwoToFiveDistinctCatalogHoldingsOfOneToFiveUnitsWhenSeeding() {
        StartupDataSeeder seeder = run(DEFAULTS, 42L);

        assertThat(seeder.seededInvestors()).allSatisfy(investor -> {
            assertThat(investor.holdings()).hasSizeBetween(2, 5);
            assertThat(CATALOG).containsAll(investor.holdings().keySet());
            assertThat(investor.holdings().values()).allSatisfy(units -> assertThat(units).isBetween(1L, 5L));
        });
        ArgumentCaptor<SeedHoldingsCommand> seeded = ArgumentCaptor.forClass(SeedHoldingsCommand.class);
        verify(seedHoldings, times(10)).seedHoldings(seeded.capture());
        for (int i = 0; i < 10; i++) {
            SeededInvestor investor = seeder.seededInvestors().get(i);
            assertThat(seeded.getAllValues().get(i).portfolioId()).isEqualTo(investor.portfolioId());
            assertThat(seeded.getAllValues().get(i).holdings()).isEqualTo(investor.holdings());
        }
    }

    @Test
    void shouldAllocateTheHeldTickersPlusOneNotHeldWithEqualWeightsAndTheRemainderLastWhenSeeding() {
        StartupDataSeeder seeder = run(DEFAULTS, 42L);

        ArgumentCaptor<SetAllocationCommand> allocated = ArgumentCaptor.forClass(SetAllocationCommand.class);
        verify(setAllocation, times(10)).setAllocation(allocated.capture());
        for (int i = 0; i < 10; i++) {
            SeededInvestor investor = seeder.seededInvestors().get(i);
            SetAllocationCommand command = allocated.getAllValues().get(i);
            List<WeightEntry> weights = command.weights();
            int k = investor.holdings().size();

            assertThat(command.portfolioId()).isEqualTo(investor.portfolioId());
            assertThat(weights).hasSize(k + 1);
            Set<String> tickers = weights.stream().map(WeightEntry::ticker).collect(Collectors.toSet());
            assertThat(tickers).hasSize(k + 1).containsAll(investor.holdings().keySet());
            assertThat(CATALOG).containsAll(tickers);
            assertThat(investor.holdings()).doesNotContainKey(weights.getLast().ticker());

            BigDecimal equal = expectedEqualWeight(k + 1);
            assertThat(weights.subList(0, k)).allSatisfy(weight -> assertThat(weight.weight()).isEqualTo(equal));
            assertThat(weights.getLast().weight())
                    .isEqualTo(new BigDecimal("100.00").subtract(equal.multiply(BigDecimal.valueOf(k))));
            assertThat(weights.stream().map(WeightEntry::weight).reduce(BigDecimal.ZERO, BigDecimal::add))
                    .isEqualTo(new BigDecimal("100.00"));
            assertThat(investor.weights()).containsExactlyEntriesOf(weights.stream()
                    .collect(Collectors.toMap(WeightEntry::ticker, WeightEntry::weight, (a, b) -> a,
                            LinkedHashMap::new)));
        }
    }

    @Test
    void shouldSplitThreeWeightsAs3333And3333And3334WhenTwoTickersAreHeld() {
        StartupDataSeeder seeder = run(properties(10, 5, 2, 2), 7L);

        assertThat(seeder.seededInvestors()).allSatisfy(investor ->
                assertThat(investor.weights().values()).containsExactly(new BigDecimal("33.33"),
                        new BigDecimal("33.33"), new BigDecimal("33.34")));
    }

    @Test
    void shouldSeedIdenticalTickersQuantitiesBalancesAndWeightsWhenTheSeedIsTheSame() {
        List<SeededInvestor> first = run(DEFAULTS, 42L).seededInvestors();
        List<SeededInvestor> second = run(DEFAULTS, 42L).seededInvestors();

        assertThat(withoutIds(second)).isEqualTo(withoutIds(first));
        // Ids are random UUIDs and are not part of the comparison (research R11).
        assertThat(second.getFirst().investorId()).isNotEqualTo(first.getFirst().investorId());
    }

    @Test
    void shouldSeedDifferentDataWhenTheSeedDiffers() {
        assertThat(withoutIds(run(DEFAULTS, 1L).seededInvestors()))
                .isNotEqualTo(withoutIds(run(DEFAULTS, 2L).seededInvestors()));
    }

    @Test
    void shouldCreateTheInvestorThenSeedItsHoldingsThenSetItsAllocationWhenSeeding() {
        StartupDataSeeder seeder = run(properties(1, 5), 42L);

        UUID portfolioId = seeder.seededInvestors().getFirst().portfolioId();
        InOrder order = inOrder(getStockAvailability, createInvestor, seedHoldings, setAllocation);
        order.verify(getStockAvailability).getStockAvailability(any());
        order.verify(createInvestor).createInvestor(any());
        order.verify(seedHoldings).seedHoldings(any());
        order.verify(setAllocation).setAllocation(any());
        assertThat(portfolioId).isNotNull();
    }

    @Test
    void shouldFailBeforeCreatingAnythingWhenTheSeedingCouldNeedMoreUnitsThanAvailable() {
        // 21 investors × 5 units = 105 > 100 units per stock, in the worst case of all holding the same stock.
        StartupDataSeeder seeder = seeder(properties(21, 5), 42L);

        assertThatThrownBy(() -> seeder.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("max-units-per-stock");

        verifyNoInteractions(createInvestor, seedHoldings, setAllocation);
        assertThat(seeder.seededInvestors()).isEmpty();
    }

    @Test
    void shouldStartWhenTheSeedingNeedsExactlyTheUnitsAvailable() {
        // 20 investors × 5 units = 100: feasible.
        assertThat(run(properties(20, 5), 42L).seededInvestors()).hasSize(20);
    }

    @Test
    void shouldFailBeforeCreatingAnythingWhenTheCatalogCannotHoldTheExtraAllocationTicker() {
        lenient().doReturn(new StockList(CATALOG.subList(0, 5))).when(listStocks).listStocks(any());
        StartupDataSeeder seeder = seeder(properties(10, 5, 2, 5), 42L);

        assertThatThrownBy(() -> seeder.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("holdings-per-investor");

        verifyNoInteractions(createInvestor, seedHoldings, setAllocation);
    }

    @Test
    void shouldCreateNothingWhenNoInvestorIsConfigured() {
        StartupDataSeeder seeder = run(properties(0, 5), 42L);

        assertThat(seeder.seededInvestors()).isEmpty();
        verifyNoInteractions(createInvestor, seedHoldings, setAllocation);
    }

    @Test
    void shouldAbortTheStartupWhenAReservationFails() {
        doThrow(new InsufficientUnitsException("T01", 5, 0)).when(seedHoldings).seedHoldings(any());
        StartupDataSeeder seeder = seeder(DEFAULTS, 42L);

        assertThatThrownBy(() -> seeder.run(new DefaultApplicationArguments()))
                .isInstanceOf(InsufficientUnitsException.class);

        verify(setAllocation, never()).setAllocation(any());
        assertThat(seeder.seededInvestors()).isEmpty();
    }

    private StartupDataSeeder run(SeedingProperties properties, Long seed) {
        reset(createInvestor, seedHoldings, setAllocation);
        marketAndInvestors();
        StartupDataSeeder seeder = seeder(properties, seed);
        seeder.run(new DefaultApplicationArguments());
        return seeder;
    }

    private StartupDataSeeder seeder(SeedingProperties properties, Long seed) {
        return new StartupDataSeeder(createInvestor, seedHoldings, setAllocation, listStocks, getStockAvailability,
                properties, new SimulationProperties(seed));
    }

    private static BigDecimal expectedEqualWeight(int tickers) {
        return new BigDecimal("100").divide(BigDecimal.valueOf(tickers), 2, RoundingMode.DOWN);
    }

    /** What SC-007 compares across restarts: everything but the random ids. */
    private static List<List<Object>> withoutIds(List<SeededInvestor> investors) {
        return investors.stream()
                .map(investor -> List.<Object>of(investor.name(), investor.initialBalance(), investor.holdings(),
                        investor.weights()))
                .toList();
    }

    private static SeedingProperties properties(int investors, int unitsMax) {
        return properties(investors, unitsMax, 2, 5);
    }

    private static SeedingProperties properties(int investors, int unitsMax, int holdingsMin, int holdingsMax) {
        return new SeedingProperties(investors,
                new SeedingProperties.BalanceRange(new BigDecimal("10000.00"), new BigDecimal("100000.00")),
                new SeedingProperties.Range(holdingsMin, holdingsMax),
                new SeedingProperties.Range(1, unitsMax));
    }
}
