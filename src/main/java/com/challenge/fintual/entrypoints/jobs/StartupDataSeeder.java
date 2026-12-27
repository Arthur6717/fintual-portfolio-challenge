package com.challenge.fintual.entrypoints.jobs;

import com.challenge.fintual.entrypoints.jobs.config.SeedingProperties;
import com.challenge.fintual.investors.application.ports.in.CreateInvestorCommand;
import com.challenge.fintual.investors.application.ports.in.CreateInvestorPort;
import com.challenge.fintual.investors.application.ports.in.CreatedInvestor;
import com.challenge.fintual.marketdata.application.ports.in.Availability;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityPort;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import com.challenge.fintual.marketdata.application.ports.in.ListStocksPort;
import com.challenge.fintual.marketdata.application.ports.in.ListStocksQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SeedHoldingsCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SeedHoldingsPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SetAllocationPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.WeightEntry;
import com.challenge.fintual.shared.domain.Amounts;
import com.challenge.fintual.shared.infrastructure.config.SimulationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Creates simulated investors on every start, so the service can be explored right away (NFR-008, spec US5;
 * research R11). It is an {@link ApplicationRunner} in {@code entrypoints/jobs} that calls only inbound ports,
 * the same ones the API uses (architecture.md, "Dependencies"), so a seeded investor behaves like any other
 * (spec US5 scenario 5).
 *
 * <p>On start:
 * <ol>
 *   <li>The catalog is read through {@link ListStocksPort} (sorted tickers, never {@code GOVT}).</li>
 *   <li>The configuration is checked against Market Data before anything is created (NFR-009, research R10):
 *       {@code holdings-per-investor.max + 1 ≤} catalog size, so the allocation's extra ticker always exists,
 *       and {@code investors × units-per-holding.max ≤ max-units-per-stock} (read through
 *       {@link GetStockAvailabilityPort}), the worst case of every investor holding the same stock. A violation
 *       throws {@link IllegalArgumentException}, which aborts {@code SpringApplication.run}.</li>
 *   <li>The whole plan is drawn from its own stream, {@code SimulationProperties.randomFor("seeding")}, so a
 *       fixed seed always gives the same tickers, quantities, balances and weights (SC-007). For each investor
 *       <i>i</i> (1..N): the name {@code Seeded investor i}; a balance uniform in cents within
 *       {@code initial-balance}; <i>k</i> holdings, <i>k</i> uniform in {@code holdings-per-investor}, of
 *       distinct catalog tickers with units uniform in {@code units-per-holding}; and one more catalog ticker
 *       not held.</li>
 *   <li>For each investor, in order: {@link CreateInvestorPort} (FR-001), {@link SeedHoldingsPort} (holdings
 *       reserved all or nothing, no price, no balance change; FR-010) and {@link SetAllocationPort} (FR-011).
 *       The allocation holds the held tickers, sorted, then the extra ticker; each weighs
 *       {@code w = truncate(100 / (k + 1))} and the last takes {@code 100 − w × k} (e.g. 33.33 / 33.33 /
 *       33.34). Any failure aborts startup.</li>
 * </ol>
 *
 * <p>Logs one INFO line per seeded investor (tickers, quantities, balance, weights) and a summary (NFR-007).
 * {@link #seededInvestors()} keeps what was seeded, for the e2e suite and for inspection.
 */
@Component
public class StartupDataSeeder implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(StartupDataSeeder.class);
    private static final String RANDOM_PURPOSE = "seeding";
    private static final String NAME_PREFIX = "Seeded investor ";
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final CreateInvestorPort createInvestor;
    private final SeedHoldingsPort seedHoldings;
    private final SetAllocationPort setAllocation;
    private final ListStocksPort listStocks;
    private final GetStockAvailabilityPort getStockAvailability;
    private final SeedingProperties properties;
    private final SimulationProperties simulation;

    /** Written once, when seeding ends; read by other threads afterwards. */
    private volatile List<SeededInvestor> seeded = List.of();

    public StartupDataSeeder(CreateInvestorPort createInvestor, SeedHoldingsPort seedHoldings,
                             SetAllocationPort setAllocation, ListStocksPort listStocks,
                             GetStockAvailabilityPort getStockAvailability, SeedingProperties properties,
                             SimulationProperties simulation) {
        this.createInvestor = createInvestor;
        this.seedHoldings = seedHoldings;
        this.setAllocation = setAllocation;
        this.listStocks = listStocks;
        this.getStockAvailability = getStockAvailability;
        this.properties = properties;
        this.simulation = simulation;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<String> catalog = listStocks.listStocks(new ListStocksQuery()).tickers();
        requireFeasible(catalog);
        List<Plan> plans = plan(catalog, simulation.randomFor(RANDOM_PURPOSE));
        List<SeededInvestor> result = new ArrayList<>(plans.size());
        for (Plan plan : plans) {
            result.add(apply(plan));
        }
        seeded = List.copyOf(result);
        LOGGER.info("Startup seeding done: investors={}, holdings={}, units={}", result.size(),
                result.stream().mapToInt(investor -> investor.holdings().size()).sum(),
                result.stream().flatMap(investor -> investor.holdings().values().stream())
                        .mapToLong(Long::longValue).sum());
    }

    /** The investors seeded at startup, in creation order; empty before seeding ends or when none is configured. */
    public List<SeededInvestor> seededInvestors() {
        return seeded;
    }

    private void requireFeasible(List<String> catalog) {
        int holdingsMax = properties.holdingsPerInvestor().max();
        if (holdingsMax + 1 > catalog.size()) {
            throw new IllegalArgumentException("seeding.holdings-per-investor.max + 1 (" + (holdingsMax + 1)
                    + ") must not exceed the catalog size (" + catalog.size() + ")");
        }
        Map<String, Availability> availability = getStockAvailability.getStockAvailability(
                new GetStockAvailabilityQuery(new HashSet<>(catalog))).items();
        long maxUnitsPerStock = availability.values().stream().mapToLong(Availability::max).min().orElse(0);
        long worstCase = (long) properties.investors() * properties.unitsPerHolding().max();
        if (worstCase > maxUnitsPerStock) {
            throw new IllegalArgumentException("seeding.investors × seeding.units-per-holding.max (" + worstCase
                    + ") must not exceed market-data.availability.max-units-per-stock (" + maxUnitsPerStock + ")");
        }
    }

    /** Draws every random value up front, in a fixed order, so the same seed gives the same plan. */
    private List<Plan> plan(List<String> catalog, Random random) {
        long minCents = cents(properties.initialBalance().min());
        long maxCents = cents(properties.initialBalance().max());
        SeedingProperties.Range holdingsRange = properties.holdingsPerInvestor();
        SeedingProperties.Range unitsRange = properties.unitsPerHolding();
        List<Plan> plans = new ArrayList<>(properties.investors());
        for (int i = 1; i <= properties.investors(); i++) {
            BigDecimal balance = BigDecimal.valueOf(minCents + random.nextLong(maxCents - minCents + 1), Amounts.SCALE);
            int held = between(random, holdingsRange);
            List<String> picked = pickDistinct(catalog, held + 1, random);
            Map<String, Long> holdings = new TreeMap<>();
            for (String ticker : picked.subList(0, held)) {
                holdings.put(ticker, (long) between(random, unitsRange));
            }
            plans.add(new Plan(NAME_PREFIX + i, balance, holdings, weights(holdings, picked.getLast())));
        }
        return plans;
    }

    private SeededInvestor apply(Plan plan) {
        CreatedInvestor created = createInvestor.createInvestor(new CreateInvestorCommand(plan.name(), plan.balance()));
        seedHoldings.seedHoldings(new SeedHoldingsCommand(created.portfolioId(), plan.holdings()));
        setAllocation.setAllocation(new SetAllocationCommand(created.portfolioId(), plan.weights().entrySet()
                .stream()
                .map(weight -> new WeightEntry(weight.getKey(), weight.getValue()))
                .toList()));
        SeededInvestor investor = new SeededInvestor(plan.name(), created.investorId(), created.accountId(),
                created.portfolioId(), plan.balance(), plan.holdings(), plan.weights());
        LOGGER.info("Investor seeded: investorId={}, accountId={}, portfolioId={}, balance={}, holdings={}, "
                        + "allocation={}", investor.investorId(), investor.accountId(), investor.portfolioId(),
                investor.initialBalance(), investor.holdings(), investor.weights());
        return investor;
    }

    /**
     * The held tickers (sorted) then the extra one, each {@code truncate(100 / (k + 1))}, the last taking the
     * remainder so they add up to exactly 100.00.
     */
    private static Map<String, BigDecimal> weights(Map<String, Long> holdings, String extra) {
        List<String> tickers = new ArrayList<>(holdings.keySet());
        tickers.add(extra);
        BigDecimal equal = Amounts.truncate(Amounts.divide(HUNDRED, BigDecimal.valueOf(tickers.size())));
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        for (String ticker : tickers.subList(0, tickers.size() - 1)) {
            weights.put(ticker, equal);
        }
        weights.put(extra, HUNDRED.subtract(equal.multiply(BigDecimal.valueOf(tickers.size() - 1))));
        return weights;
    }

    /** {@code count} distinct tickers in random order: a partial Fisher–Yates shuffle of a copy of the catalog. */
    private static List<String> pickDistinct(List<String> catalog, int count, Random random) {
        List<String> pool = new ArrayList<>(catalog);
        for (int j = 0; j < count; j++) {
            Collections.swap(pool, j, j + random.nextInt(pool.size() - j));
        }
        return List.copyOf(pool.subList(0, count));
    }

    private static int between(Random random, SeedingProperties.Range range) {
        return range.min() + random.nextInt(range.max() - range.min() + 1);
    }

    private static long cents(BigDecimal amount) {
        return Amounts.normalize(amount).movePointRight(Amounts.SCALE).longValueExact();
    }

    /** What is drawn for one investor before anything is created. */
    private record Plan(String name, BigDecimal balance, Map<String, Long> holdings, Map<String, BigDecimal> weights) {
    }

    /**
     * One investor created by the seeding.
     *
     * @param name           {@code Seeded investor i}, 1-based
     * @param investorId     the new investor
     * @param accountId      its account
     * @param portfolioId    its portfolio
     * @param initialBalance its initial {@code GOVT} balance, 2 decimals
     * @param holdings       the whole shares assigned per ticker, sorted by ticker
     * @param weights        the allocation set, in order: the held tickers, then the one not held
     */
    public record SeededInvestor(String name, UUID investorId, UUID accountId, UUID portfolioId,
                                 BigDecimal initialBalance, Map<String, Long> holdings,
                                 Map<String, BigDecimal> weights) {

        public SeededInvestor {
            Objects.requireNonNull(name, "name");
            holdings = Collections.unmodifiableMap(new LinkedHashMap<>(holdings));
            weights = Collections.unmodifiableMap(new LinkedHashMap<>(weights));
        }
    }
}
