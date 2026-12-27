package com.challenge.fintual.e2e.portfoliomanagement;

import com.challenge.fintual.e2e.ApiClient;
import com.challenge.fintual.e2e.investors.KnownInvestors;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.challenge.fintual.e2e.JsonAmounts.assertAmount;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Steps of {@code features/portfoliomanagement/allocation.feature} and {@code rebalance.feature}, over HTTP
 * ({@code PUT /api/v1/portfolios/{id}/allocation}, {@code GET /api/v1/portfolios/{id}/rebalance}; spec US4).
 *
 * <p>Weights are sent as {@link BigDecimal}s written exactly as in the feature, so {@code 40.005} reaches the
 * service unchanged. Cucumber creates a new instance per scenario, so the noted portfolio is that scenario's.
 */
public class RebalanceSteps {

    private final ApiClient apiClient;
    private final KnownInvestors investors;
    private String notedPortfolio;

    public RebalanceSteps(ApiClient apiClient, KnownInvestors investors) {
        this.apiClient = apiClient;
        this.investors = investors;
    }

    @When("the allocation of {string} is set to:")
    public void theAllocationIsSetTo(String investor, DataTable table) {
        List<Map<String, Object>> weights = new ArrayList<>();
        for (Map<String, String> row : table.asMaps()) {
            weights.add(Map.of("ticker", row.get("ticker"), "weight", new BigDecimal(row.get("weight"))));
        }
        apiClient.put(portfolio(investor) + "/allocation", Map.of("weights", weights));
    }

    @Then("the allocation is stored with:")
    public void theAllocationIsStoredWith(DataTable table) {
        ApiClient.Response response = apiClient.lastResponse();
        assertThat(response.status()).as("allocation status, body: %s", response.body()).isEqualTo(200);
        JsonNode weights = response.json().get("weights");
        List<Map<String, String>> expected = table.asMaps();
        assertThat(weights.size()).isEqualTo(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            assertThat(weights.get(i).get("ticker").asString()).isEqualTo(expected.get(i).get("ticker"));
            assertAmount(response, "weight", expected.get(i).get("weight"));
        }
    }

    @When("the rebalance of {string} is requested")
    public void theRebalanceIsRequested(String investor) {
        apiClient.get(portfolio(investor) + "/rebalance");
    }

    @Then("the rebalance shows an invested value of {string}")
    public void theRebalanceShowsAnInvestedValueOf(String invested) {
        assertAmount(report(), "investedValue", invested);
    }

    @Then("the rebalance suggests nothing")
    public void theRebalanceSuggestsNothing() {
        ApiClient.Response response = report();
        assertThat(response.json().get("suggestions").isEmpty()).as("suggestions in %s", response.body()).isTrue();
    }

    @Then("the rebalance suggests:")
    public void theRebalanceSuggests(DataTable table) {
        ApiClient.Response response = report();
        JsonNode suggestions = response.json().get("suggestions");
        List<Map<String, String>> expected = table.asMaps();
        assertThat(suggestions.size()).as("suggestions in %s", response.body()).isEqualTo(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            JsonNode actual = suggestions.get(i);
            Map<String, String> row = expected.get(i);
            assertThat(actual.get("ticker").asString()).as("ticker #%d", i).isEqualTo(row.get("ticker"));
            assertThat(actual.get("action").asString()).as("action of %s", row.get("ticker")).isEqualTo(row.get("action"));
            assertThat(actual.get("quantity").asLong()).as("quantity of %s", row.get("ticker"))
                    .isEqualTo(Long.parseLong(row.get("quantity")));
            assertThat(new BigDecimal(actual.get("amount").asString())).as("amount of %s", row.get("ticker"))
                    .isEqualByComparingTo(row.get("amount"));
            assertThat(new BigDecimal(actual.get("dropPercent").asString())).as("drop of %s", row.get("ticker"))
                    .isEqualByComparingTo(row.get("dropPercent"));
            assertThat(actual.get("level").asString()).as("level of %s", row.get("ticker")).isEqualTo(row.get("level"));
        }
    }

    @Given("the portfolio of {string} is noted")
    public void thePortfolioIsNoted(String investor) {
        notedPortfolio = view(investor);
    }

    @Then("the portfolio of {string} is as noted")
    public void thePortfolioIsAsNoted(String investor) {
        assertThat(view(investor)).as("portfolio view after the rebalance").isEqualTo(notedPortfolio);
    }

    private String view(String investor) {
        ApiClient.Response response = apiClient.get(portfolio(investor));
        assertThat(response.status()).as("portfolio view, body: %s", response.body()).isEqualTo(200);
        return response.body();
    }

    private ApiClient.Response report() {
        ApiClient.Response response = apiClient.lastResponse();
        assertThat(response.status()).as("rebalance status, body: %s", response.body()).isEqualTo(200);
        return response;
    }

    private String portfolio(String investor) {
        return "/api/v1/portfolios/" + investors.get(investor).portfolioId();
    }
}
