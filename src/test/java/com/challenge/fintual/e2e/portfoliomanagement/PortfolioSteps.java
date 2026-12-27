package com.challenge.fintual.e2e.portfoliomanagement;

import com.challenge.fintual.e2e.ApiClient;
import com.challenge.fintual.e2e.investors.KnownInvestors;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import tools.jackson.databind.JsonNode;

import static com.challenge.fintual.e2e.JsonAmounts.assertAmount;
import static org.assertj.core.api.Assertions.assertThat;

/** Steps that view a portfolio over HTTP ({@code GET /api/v1/portfolios/{id}}, FR-003). */
public class PortfolioSteps {

    private final ApiClient apiClient;
    private final KnownInvestors investors;

    public PortfolioSteps(ApiClient apiClient, KnownInvestors investors) {
        this.apiClient = apiClient;
        this.investors = investors;
    }

    @When("the portfolio of {string} is viewed")
    public void thePortfolioOfIsViewed(String investor) {
        apiClient.get("/api/v1/portfolios/" + investors.get(investor).portfolioId());
    }

    @Then("the portfolio has no holdings")
    public void thePortfolioHasNoHoldings() {
        ApiClient.Response response = viewed();
        assertThat(response.json().get("holdings").isEmpty()).as("holdings in %s", response.body()).isTrue();
    }

    @Then("the portfolio holds {long} {string}")
    public void thePortfolioHolds(long quantity, String ticker) {
        ApiClient.Response response = viewed();
        long held = 0;
        for (JsonNode holding : response.json().get("holdings")) {
            if (holding.get("ticker").asString().equals(ticker)) {
                held = holding.get("quantity").asLong();
            }
        }
        assertThat(held).as("%s held in %s", ticker, response.body()).isEqualTo(quantity);
    }

    @Then("the portfolio shows a GOVT balance of {string}")
    public void thePortfolioShowsAGovtBalanceOf(String balance) {
        assertAmount(viewed(), "govtBalance", balance);
    }

    private ApiClient.Response viewed() {
        ApiClient.Response response = apiClient.lastResponse();
        assertThat(response.status()).as("portfolio view status, body: %s", response.body()).isEqualTo(200);
        return response;
    }
}
