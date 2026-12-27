package com.challenge.fintual.e2e.seeding;

import com.challenge.fintual.e2e.ApiClient;
import com.challenge.fintual.e2e.investors.KnownInvestors;
import com.challenge.fintual.entrypoints.jobs.StartupDataSeeder;
import com.challenge.fintual.entrypoints.jobs.StartupDataSeeder.SeededInvestor;
import com.challenge.fintual.marketdata.application.ports.in.Availability;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.challenge.fintual.e2e.JsonAmounts.assertAmount;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Steps of {@code features/seeding/seeding.feature} (spec US5 scenarios 1–3 and 5).
 *
 * <p>The seeded data is random (seed 42 in the {@code e2e} profile), so the expected values come from
 * {@link StartupDataSeeder#seededInvestors()}, what the seeder sent through the inbound ports, and are checked
 * against what the service shows over HTTP and the units Market Data reports. A seeded investor can be given a
 * name ({@link KnownInvestors}), so the steps of the other features drive it like any investor created over
 * HTTP.
 */
public class SeedingSteps {

    private final ApiClient apiClient;
    private final KnownInvestors investors;
    private final StartupDataSeeder seeder;
    private final AvailabilityAfterSeeding availabilityAfterSeeding;
    private final Map<String, SeededInvestor> seededByName = new HashMap<>();

    public SeedingSteps(ApiClient apiClient, KnownInvestors investors, StartupDataSeeder seeder,
                        AvailabilityAfterSeeding availabilityAfterSeeding) {
        this.apiClient = apiClient;
        this.investors = investors;
        this.seeder = seeder;
        this.availabilityAfterSeeding = availabilityAfterSeeding;
    }

    @Then("{int} investors were seeded at startup")
    public void investorsWereSeededAtStartup(int count) {
        assertThat(seeder.seededInvestors()).hasSize(count);
    }

    @Then("every seeded portfolio shows its seeded holdings and its initial balance untouched")
    public void everySeededPortfolioShowsItsSeededHoldingsAndItsInitialBalanceUntouched() {
        for (SeededInvestor investor : seeder.seededInvestors()) {
            ApiClient.Response response = apiClient.get("/api/v1/portfolios/" + investor.portfolioId());
            assertThat(response.status()).as("view of %s, body: %s", investor.name(), response.body())
                    .isEqualTo(200);
            assertThat(heldIn(response)).as("holdings of %s", investor.name()).isEqualTo(investor.holdings());
            // No balance is decreased by the seeding (NFR-008).
            assertAmount(response, "govtBalance", investor.initialBalance().toPlainString());
        }
    }

    @Then("every seeded investor has between {int} and {int} holdings of {int} to {int} units and a balance "
            + "between {string} and {string}")
    public void everySeededInvestorIsWithinTheRanges(int minHoldings, int maxHoldings, int minUnits, int maxUnits,
                                                     String minBalance, String maxBalance) {
        assertThat(seeder.seededInvestors()).allSatisfy(investor -> {
            assertThat(investor.holdings()).hasSizeBetween(minHoldings, maxHoldings);
            assertThat(investor.holdings().values())
                    .allSatisfy(units -> assertThat(units).isBetween((long) minUnits, (long) maxUnits));
            assertThat(investor.initialBalance())
                    .isBetween(new BigDecimal(minBalance), new BigDecimal(maxBalance));
            assertThat(investor.initialBalance().scale()).isEqualTo(2);
        });
    }

    @Then("every seeded allocation holds the held tickers plus one not held, with equal weights and the "
            + "remainder on the last, adding up to {string}")
    public void everySeededAllocationIsEqualWeightedOverTheHeldTickersPlusOne(String total) {
        for (SeededInvestor investor : seeder.seededInvestors()) {
            List<String> tickers = List.copyOf(investor.weights().keySet());
            List<BigDecimal> weights = List.copyOf(investor.weights().values());
            int held = investor.holdings().size();
            assertThat(tickers).as("allocation of %s", investor.name()).hasSize(held + 1)
                    .containsAll(investor.holdings().keySet());
            assertThat(investor.holdings()).doesNotContainKey(tickers.getLast());
            assertThat(weights.subList(0, held)).as("equal weights of %s", investor.name())
                    .allSatisfy(weight -> assertThat(weight).isEqualTo(weights.getFirst()));
            assertThat(weights.getLast()).isGreaterThanOrEqualTo(weights.getFirst());
            assertThat(weights.stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualTo(new BigDecimal(total));
        }
    }

    @Then("every seeded portfolio can be rebalanced")
    public void everySeededPortfolioCanBeRebalanced() {
        // Without an allocation the rebalance is rejected with 422 (FR-011), so 200 shows it is set.
        for (SeededInvestor investor : seeder.seededInvestors()) {
            ApiClient.Response response = apiClient.get("/api/v1/portfolios/" + investor.portfolioId()
                    + "/rebalance");
            assertThat(response.status()).as("rebalance of %s, body: %s", investor.name(), response.body())
                    .isEqualTo(200);
        }
    }

    @Then("right after the seeding, each stock's available units were its maximum minus the units seeded")
    public void eachStocksAvailableUnitsWereItsMaximumMinusTheUnitsSeeded() {
        Map<String, Long> seededUnits = new HashMap<>();
        for (SeededInvestor investor : seeder.seededInvestors()) {
            investor.holdings().forEach((ticker, units) -> seededUnits.merge(ticker, units, Long::sum));
        }
        Map<String, Availability> snapshot = availabilityAfterSeeding.snapshot();
        assertThat(snapshot.keySet()).containsAll(seededUnits.keySet());
        assertThat(seededUnits).as("some units were seeded").isNotEmpty();
        snapshot.forEach((ticker, availability) -> assertThat(availability.available())
                .as("units of %s right after the seeding", ticker)
                .isEqualTo(availability.max() - seededUnits.getOrDefault(ticker, 0L)));
    }

    @Given("the seeded investor {int} is known as {string}")
    public void theSeededInvestorIsKnownAs(int number, String name) {
        SeededInvestor investor = seeder.seededInvestors().get(number - 1);
        investors.remember(name, new KnownInvestors.Ids(investor.investorId(), investor.accountId(),
                investor.portfolioId()));
        seededByName.put(name, investor);
    }

    @Then("the portfolio of {string} shows its seeded balance plus {string}")
    public void thePortfolioShowsItsSeededBalancePlus(String name, String delta) {
        SeededInvestor investor = seeded(name);
        ApiClient.Response response = view(investor);
        assertAmount(response, "govtBalance", investor.initialBalance().add(new BigDecimal(delta)).toPlainString());
    }

    @Then("the portfolio of {string} holds its seeded quantity of {string} plus {long}")
    public void thePortfolioHoldsItsSeededQuantityPlus(String name, String ticker, long extra) {
        SeededInvestor investor = seeded(name);
        long expected = investor.holdings().getOrDefault(ticker, 0L) + extra;
        assertThat(heldIn(view(investor)).getOrDefault(ticker, 0L)).as("%s held by %s", ticker, name)
                .isEqualTo(expected);
    }

    @Then("the rebalance values every share held by {string} at {string}")
    public void theRebalanceValuesEveryShareHeldAt(String name, String price) {
        ApiClient.Response report = apiClient.lastResponse();
        assertThat(report.status()).as("rebalance status, body: %s", report.body()).isEqualTo(200);
        long shares = heldIn(view(seeded(name))).values().stream().mapToLong(Long::longValue).sum();
        BigDecimal expected = new BigDecimal(price).multiply(BigDecimal.valueOf(shares));
        assertThat(new BigDecimal(report.json().get("investedValue").asString())).isEqualByComparingTo(expected);
    }

    private SeededInvestor seeded(String name) {
        SeededInvestor investor = seededByName.get(name);
        if (investor == null) {
            throw new IllegalStateException("No seeded investor is known as " + name + " in this scenario");
        }
        return investor;
    }

    private ApiClient.Response view(SeededInvestor investor) {
        ApiClient.Response response = apiClient.get("/api/v1/portfolios/" + investor.portfolioId());
        assertThat(response.status()).as("portfolio view, body: %s", response.body()).isEqualTo(200);
        return response;
    }

    private static Map<String, Long> heldIn(ApiClient.Response response) {
        Map<String, Long> held = new LinkedHashMap<>();
        for (JsonNode holding : response.json().get("holdings")) {
            held.put(holding.get("ticker").asString(), holding.get("quantity").asLong());
        }
        return held;
    }
}
