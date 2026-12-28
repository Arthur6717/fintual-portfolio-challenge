package com.challenge.fintual.e2e.marketdata;

import com.challenge.fintual.marketdata.application.ports.in.GetCurrentPricesPort;
import com.challenge.fintual.marketdata.application.ports.in.GetCurrentPricesQuery;
import com.challenge.fintual.marketdata.application.ports.in.GetLastClosePricesPort;
import com.challenge.fintual.marketdata.application.ports.in.GetLastClosePricesQuery;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityPort;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import com.challenge.fintual.marketdata.application.ports.in.ListStocksPort;
import com.challenge.fintual.marketdata.application.ports.in.ListStocksQuery;
import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsCommand;
import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsCommand.Mode;
import com.challenge.fintual.marketdata.application.ports.in.ReserveUnitsPort;
import com.challenge.fintual.marketdata.application.ports.in.ReturnUnitsCommand;
import com.challenge.fintual.marketdata.application.ports.in.ReturnUnitsPort;
import com.challenge.fintual.marketdata.domain.exceptions.UnknownStockException;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Steps of {@code features/marketdata/market_data.feature}, which drive Market Data through its inbound ports
 * from the running application's Spring context (research R13).
 *
 * <p>Test price history ({@code src/test/resources/marketdata/price-history-e2e.json}): every catalog ticker
 * has the closes 95.00, 97.50 and 100.00 on 2026-12-24, 25 and 26. No ticker has different closes.
 *
 * <p>Units are shared by every scenario and feature (e.g. the startup seeding reserves some), so unit checks
 * are relative to the availability noted at the start of each scenario. Cucumber creates a new instance of
 * this class per scenario, so its fields hold one scenario's state.
 */
public class MarketDataSteps {

    private final ListStocksPort listStocks;
    private final GetCurrentPricesPort getCurrentPrices;
    private final GetLastClosePricesPort getLastClosePrices;
    private final GetStockAvailabilityPort getStockAvailability;
    private final ReserveUnitsPort reserveUnits;
    private final ReturnUnitsPort returnUnits;
    private final FixedPriceVariationSource variations;

    private List<String> catalog;
    private Map<String, BigDecimal> prices;
    private RuntimeException rejection;
    private long notedUnits;
    private long reservedUnits;

    public MarketDataSteps(ListStocksPort listStocks, GetCurrentPricesPort getCurrentPrices,
                           GetLastClosePricesPort getLastClosePrices, GetStockAvailabilityPort getStockAvailability,
                           ReserveUnitsPort reserveUnits, ReturnUnitsPort returnUnits,
                           FixedPriceVariationSource variations) {
        this.listStocks = listStocks;
        this.getCurrentPrices = getCurrentPrices;
        this.getLastClosePrices = getLastClosePrices;
        this.getStockAvailability = getStockAvailability;
        this.reserveUnits = reserveUnits;
        this.returnUnits = returnUnits;
        this.variations = variations;
    }

    @Before
    public void resetVariations() {
        variations.reset();
    }

    // --- catalog ---

    @When("the stock catalog is listed")
    public void theStockCatalogIsListed() {
        catalog = listStocks.listStocks(new ListStocksQuery()).tickers();
    }

    @Then("the catalog contains the tickers:")
    public void theCatalogContainsTheTickers(List<String> tickers) {
        assertThat(catalog).containsAll(tickers).isSorted();
    }

    @Then("the catalog does not contain {string}")
    public void theCatalogDoesNotContain(String ticker) {
        assertThat(catalog).doesNotContain(ticker);
    }

    // --- prices ---

    @Given("the price variations are:")
    public void thePriceVariationsAre(DataTable table) {
        for (Map<String, String> row : table.asMaps()) {
            variations.set(row.get("ticker"), new BigDecimal(row.get("variation")));
        }
    }

    @When("the current prices of {string} are requested")
    public void theCurrentPricesAreRequested(String tickers) {
        try {
            prices = getCurrentPrices.getCurrentPrices(new GetCurrentPricesQuery(tickersOf(tickers))).prices();
        } catch (UnknownStockException e) {
            rejection = e;
        }
    }

    @When("the last close prices of {string} are requested")
    public void theLastClosePricesAreRequested(String tickers) {
        prices = getLastClosePrices.getLastClosePrices(new GetLastClosePricesQuery(tickersOf(tickers))).prices();
    }

    @Then("the prices are:")
    public void thePricesAre(DataTable table) {
        Map<String, BigDecimal> expected = table.asMaps().stream()
                .collect(Collectors.toMap(row -> row.get("ticker"), row -> new BigDecimal(row.get("price"))));
        assertThat(prices).isEqualTo(expected);
    }

    @Then("the request is rejected because {string} is not a known stock")
    public void theRequestIsRejectedBecauseIsNotAKnownStock(String ticker) {
        assertThat(rejection).isInstanceOf(UnknownStockException.class);
        assertThat(((UnknownStockException) rejection).tickers()).containsExactly(ticker);
    }

    // --- units ---

    @Given("the available units of {string} are noted")
    public void theAvailableUnitsAreNoted(String ticker) {
        notedUnits = available(ticker);
    }

    @When("{long} units of {string} are reserved all or nothing")
    public void unitsAreReservedAllOrNothing(long quantity, String ticker) {
        reservedUnits = reserve(ticker, quantity, Mode.ALL_OR_NOTHING);
    }

    @When("all the noted units of {string} plus {long} are reserved all or nothing")
    public void allTheNotedUnitsPlusAreReservedAllOrNothing(String ticker, long extra) {
        reservedUnits = reserve(ticker, notedUnits + extra, Mode.ALL_OR_NOTHING);
    }

    @When("all the noted units of {string} plus {long} are reserved up to what is available")
    public void allTheNotedUnitsPlusAreReservedUpTo(String ticker, long extra) {
        reservedUnits = reserve(ticker, notedUnits + extra, Mode.UP_TO);
    }

    @When("{long} units of {string} are returned")
    public void unitsAreReturned(long quantity, String ticker) {
        returnUnits.returnUnits(new ReturnUnitsCommand(ticker, quantity));
    }

    @When("the reserved units of {string} are returned")
    public void theReservedUnitsAreReturned(String ticker) {
        returnUnits.returnUnits(new ReturnUnitsCommand(ticker, reservedUnits));
    }

    @Then("{long} units are reserved")
    public void unitsAreReserved(long quantity) {
        assertThat(reservedUnits).isEqualTo(quantity);
    }

    @Then("all the noted units are reserved")
    public void allTheNotedUnitsAreReserved() {
        assertThat(reservedUnits).isEqualTo(notedUnits);
    }

    @Then("the available units of {string} are {long} fewer than noted")
    public void theAvailableUnitsAreFewerThanNoted(String ticker, long fewer) {
        assertThat(available(ticker)).isEqualTo(notedUnits - fewer);
    }

    @Then("the available units of {string} are as noted")
    public void theAvailableUnitsAreAsNoted(String ticker) {
        assertThat(available(ticker)).isEqualTo(notedUnits);
    }

    @Then("the available units of {string} are {long}")
    public void theAvailableUnitsAre(String ticker, long expected) {
        assertThat(available(ticker)).isEqualTo(expected);
    }

    private long reserve(String ticker, long quantity, Mode mode) {
        return reserveUnits.reserveUnits(new ReserveUnitsCommand(ticker, quantity, mode)).quantity();
    }

    private long available(String ticker) {
        return getStockAvailability.getStockAvailability(new GetStockAvailabilityQuery(Set.of(ticker)))
                .items().get(ticker).available();
    }

    private static Set<String> tickersOf(String commaSeparated) {
        return Arrays.stream(commaSeparated.split(",")).map(String::trim).collect(Collectors.toSet());
    }
}
