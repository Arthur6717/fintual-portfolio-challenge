package com.challenge.fintual.e2e.portfoliomanagement;

import com.challenge.fintual.e2e.ApiClient;
import com.challenge.fintual.e2e.investors.KnownInvestors;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityPort;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.Set;

import static com.challenge.fintual.e2e.JsonAmounts.assertAmount;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Steps of {@code features/portfoliomanagement/orders.feature}, over HTTP
 * ({@code POST /api/v1/portfolios/{id}/orders}; spec US3).
 *
 * <p>Units are shared by every scenario, so "leaves only N units" reads the units available now through
 * Market Data's inbound port and buys the rest over HTTP, as another investor would.
 */
public class OrderSteps {

    private final ApiClient apiClient;
    private final KnownInvestors investors;
    private final GetStockAvailabilityPort getStockAvailability;

    public OrderSteps(ApiClient apiClient, KnownInvestors investors, GetStockAvailabilityPort getStockAvailability) {
        this.apiClient = apiClient;
        this.investors = investors;
        this.getStockAvailability = getStockAvailability;
    }

    @When("{string} places a {string} buy of {long} {string}")
    public void placesABuy(String investor, String type, long quantity, String ticker) {
        apiClient.post(ordersOf(investor), Map.of("side", "BUY", "type", type, "ticker", ticker, "quantity", quantity));
    }

    @When("{string} places a sell of {long} {string}")
    public void placesASell(String investor, long quantity, String ticker) {
        apiClient.post(ordersOf(investor), Map.of("side", "SELL", "ticker", ticker, "quantity", quantity));
    }

    @Given("{string} buys all but {long} of the available units of {string}")
    public void buysAllButOfTheAvailableUnits(String investor, long left, String ticker) {
        long available = getStockAvailability.getStockAvailability(new GetStockAvailabilityQuery(Set.of(ticker)))
                .items().get(ticker).available();
        assertThat(available).as("units of %s available before the scenario", ticker).isGreaterThan(left);
        placesABuy(investor, "FILL_OR_KILL", available - left, ticker);
        theOrderIsWithOfExecuted("FILLED", available - left, available - left);
    }

    @Then("the order is {string} with {long} of {long} executed")
    public void theOrderIsWithOfExecuted(String status, long executed, long requested) {
        ApiClient.Response response = apiClient.lastResponse();
        assertThat(response.status()).as("order status, body: %s", response.body()).isEqualTo(201);
        JsonNode json = response.json();
        assertThat(json.get("status").asString()).isEqualTo(status);
        assertThat(json.get("executedQuantity").asLong()).isEqualTo(executed);
        assertThat(json.get("requestedQuantity").asLong()).isEqualTo(requested);
    }

    @Then("the order has a price of {string} and an amount of {string}")
    public void theOrderHasAPriceAndAnAmount(String price, String amount) {
        ApiClient.Response response = apiClient.lastResponse();
        assertAmount(response, "price", price);
        assertAmount(response, "amount", amount);
    }

    private String ordersOf(String investor) {
        return "/api/v1/portfolios/" + investors.get(investor).portfolioId() + "/orders";
    }
}
