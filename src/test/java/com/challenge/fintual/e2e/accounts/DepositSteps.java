package com.challenge.fintual.e2e.accounts;

import com.challenge.fintual.e2e.ApiClient;
import com.challenge.fintual.e2e.investors.KnownInvestors;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.challenge.fintual.e2e.JsonAmounts.assertAmount;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Steps of {@code features/accounts/deposits.feature}, over HTTP (spec US2 scenarios 4–7).
 *
 * <p>Cucumber creates a new instance per scenario, so the deposits kept here are those of one scenario.
 */
public class DepositSteps {

    private final ApiClient apiClient;
    private final KnownInvestors investors;
    private final List<ApiClient.Response> deposits = new ArrayList<>();

    public DepositSteps(ApiClient apiClient, KnownInvestors investors) {
        this.apiClient = apiClient;
        this.investors = investors;
    }

    @When("{string} is deposited into the account of {string}")
    public void isDepositedIntoTheAccountOf(String amount, String investor) {
        deposit(investors.get(investor).accountId().toString(), amount);
    }

    @When("{string} is deposited into the account {string}")
    public void isDepositedIntoTheAccount(String amount, String accountId) {
        deposit(accountId, amount);
    }

    @Then("the deposit has an id, the account of {string} and a timestamp")
    public void theDepositHasAnIdTheAccountAndATimestamp(String investor) {
        JsonNode json = lastDeposit().json();
        assertThat(UUID.fromString(json.get("depositId").asString())).isNotNull();
        assertThat(UUID.fromString(json.get("accountId").asString())).isEqualTo(investors.get(investor).accountId());
        assertThat(Instant.parse(json.get("timestamp").asString())).isNotNull();
    }

    @Then("the deposit shows an amount of {string} and a balance of {string}")
    public void theDepositShowsAnAmountAndABalance(String amount, String balance) {
        ApiClient.Response response = lastDeposit();
        assertThat(response.status()).as("deposit status, body: %s", response.body()).isEqualTo(201);
        assertAmount(response, "amount", amount);
        assertAmount(response, "balance", balance);
    }

    @Then("the two deposits have different ids")
    public void theTwoDepositsHaveDifferentIds() {
        assertThat(deposits).hasSize(2).allSatisfy(response -> assertThat(response.status()).isEqualTo(201));
        assertThat(deposits.get(0).json().get("depositId").asString())
                .isNotEqualTo(deposits.get(1).json().get("depositId").asString());
    }

    private void deposit(String accountId, String amount) {
        deposits.add(apiClient.post("/api/v1/accounts/" + accountId + "/deposits",
                Map.of("amount", new BigDecimal(amount))));
    }

    private ApiClient.Response lastDeposit() {
        assertThat(deposits).as("deposits sent in this scenario").isNotEmpty();
        return deposits.getLast();
    }
}
