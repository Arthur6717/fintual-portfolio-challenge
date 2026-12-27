package com.challenge.fintual.e2e.investors;

import com.challenge.fintual.e2e.ApiClient;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Steps of {@code features/investors/create_investor.feature}, over HTTP (spec US2 scenarios 1–3).
 *
 * <p>Amounts are written in the features as strings and sent as {@link BigDecimal}s, so the JSON carries
 * exactly the digits of the feature ({@code 1000} vs {@code 1000.00}).
 */
public class InvestorSteps {

    private static final String INVESTORS = "/api/v1/investors";

    private final ApiClient apiClient;
    private final KnownInvestors investors;

    public InvestorSteps(ApiClient apiClient, KnownInvestors investors) {
        this.apiClient = apiClient;
        this.investors = investors;
    }

    @Given("an investor {string} with an initial balance of {string}")
    public void anInvestorWithAnInitialBalanceOf(String name, String initialBalance) {
        ApiClient.Response response = create(name, initialBalance);
        assertThat(response.status()).as("investor creation, body: %s", response.body()).isEqualTo(201);
    }

    @When("the investor {string} is created with an initial balance of {string}")
    public void theInvestorIsCreatedWithAnInitialBalanceOf(String name, String initialBalance) {
        create(name, initialBalance);
    }

    @When("an investor is created with the body:")
    public void anInvestorIsCreatedWithTheBody(String body) {
        apiClient.post(INVESTORS, body);
    }

    @Then("the response holds three different ids: investor, account and portfolio")
    public void theResponseHoldsThreeDifferentIds() {
        JsonNode json = apiClient.lastResponse().json();
        Set<UUID> ids = Set.of(
                UUID.fromString(json.get("investorId").asString()),
                UUID.fromString(json.get("accountId").asString()),
                UUID.fromString(json.get("portfolioId").asString()));
        assertThat(ids).hasSize(3);
    }

    private ApiClient.Response create(String name, String initialBalance) {
        ApiClient.Response response = apiClient.post(INVESTORS,
                Map.of("name", name, "initialBalance", new BigDecimal(initialBalance)));
        if (response.status() == 201) {
            JsonNode json = response.json();
            investors.remember(name, new KnownInvestors.Ids(
                    UUID.fromString(json.get("investorId").asString()),
                    UUID.fromString(json.get("accountId").asString()),
                    UUID.fromString(json.get("portfolioId").asString())));
        }
        return response;
    }
}
