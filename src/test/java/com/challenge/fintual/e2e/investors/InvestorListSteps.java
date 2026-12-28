package com.challenge.fintual.e2e.investors;

import com.challenge.fintual.e2e.ApiClient;
import com.challenge.fintual.entrypoints.jobs.StartupDataSeeder;
import com.challenge.fintual.entrypoints.jobs.StartupDataSeeder.SeededInvestor;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import tools.jackson.databind.JsonNode;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Steps of {@code features/investors/list_investors.feature} ({@code GET /api/v1/investors}, FR-013).
 *
 * <p>The listing is shared with every other scenario of the run, so the steps look investors up by id and
 * compare positions, never totals. The order is checked with the FR-013 rule itself: a
 * {@code Collator.getInstance(Locale.ROOT)} at {@code PRIMARY} strength on the names, then the ids as text.
 */
public class InvestorListSteps {

    private static final String INVESTORS = "/api/v1/investors";

    private final ApiClient apiClient;
    private final KnownInvestors investors;
    private final StartupDataSeeder seeder;
    private final List<String> repeatedBodies = new ArrayList<>();

    public InvestorListSteps(ApiClient apiClient, KnownInvestors investors, StartupDataSeeder seeder) {
        this.apiClient = apiClient;
        this.investors = investors;
        this.seeder = seeder;
    }

    @When("the investors are listed")
    public void theInvestorsAreListed() {
        apiClient.get(INVESTORS);
    }

    @When("the investors are listed {int} times in a row")
    public void theInvestorsAreListedTimesInARow(int times) {
        for (int i = 0; i < times; i++) {
            ApiClient.Response response = apiClient.get(INVESTORS);
            assertThat(response.status()).as("listing %d, body: %s", i + 1, response.body()).isEqualTo(200);
            repeatedBodies.add(response.body());
        }
    }

    @Then("every listing is identical to the first")
    public void everyListingIsIdenticalToTheFirst() {
        assertThat(repeatedBodies).isNotEmpty().allMatch(body -> body.equals(repeatedBodies.getFirst()));
    }

    @Then("every seeded investor is listed with the investor, account and portfolio ids it was seeded with")
    public void everySeededInvestorIsListedWithItsSeededIds() {
        List<Item> listed = listed();
        for (SeededInvestor seeded : seeder.seededInvestors()) {
            assertThat(listed).as("listing of %s", seeded.name())
                    .containsOnlyOnce(new Item(seeded.investorId(), seeded.name(), seeded.accountId(),
                            seeded.portfolioId()));
        }
    }

    @Then("each of the investors {string}, {string}, {string}, {string} and {string} is listed once with the ids "
            + "its creation returned")
    public void eachOfTheInvestorsIsListedOnceWithItsIds(String first, String second, String third, String fourth,
                                                          String fifth) {
        List<Item> listed = listed();
        for (String name : List.of(first, second, third, fourth, fifth)) {
            KnownInvestors.Ids ids = investors.get(name);
            List<Item> matching = listed.stream().filter(item -> item.investorId().equals(ids.investorId())).toList();
            assertThat(matching).as("listing of %s", name).hasSize(1);
            assertThat(matching.getFirst().accountId()).as("account of %s", name).isEqualTo(ids.accountId());
            assertThat(matching.getFirst().portfolioId()).as("portfolio of %s", name).isEqualTo(ids.portfolioId());
        }
    }

    @Then("the investor {string} is listed with the name {string}")
    public void theInvestorIsListedWithTheName(String knownAs, String name) {
        assertThat(listed().get(positionOf(knownAs)).name()).isEqualTo(name);
    }

    @Then("the investor {string} is listed before {string}")
    public void theInvestorIsListedBefore(String earlier, String later) {
        assertThat(positionOf(earlier)).as("position of %s against %s", earlier, later)
                .isLessThan(positionOf(later));
    }

    @Then("the investors whose name compares equal to {string} include {string} and {string}, ordered by investor id")
    public void theInvestorsWhoseNameComparesEqualInclude(String name, String first, String second) {
        Collator collator = collator();
        List<Item> equalNames = listed().stream().filter(item -> collator.compare(item.name(), name) == 0).toList();
        assertThat(equalNames).extracting(Item::investorId)
                .contains(investors.get(first).investorId(), investors.get(second).investorId());
        assertThat(equalNames).extracting(item -> item.investorId().toString()).isSorted();
    }

    @Then("the whole list is ordered by name ignoring case and accents, then by investor id")
    public void theWholeListIsInOrder() {
        Collator collator = collator();
        List<Item> listed = listed();
        for (int i = 1; i < listed.size(); i++) {
            Item previous = listed.get(i - 1);
            Item current = listed.get(i);
            int byName = collator.compare(previous.name(), current.name());
            assertThat(byName <= 0
                    && (byName != 0 || previous.investorId().toString().compareTo(current.investorId().toString()) < 0))
                    .as("%s listed before %s", previous, current).isTrue();
        }
    }

    @Then("every listed portfolio opens and shows the account id the listing gave")
    public void everyListedPortfolioOpens() {
        for (Item item : listed()) {
            ApiClient.Response response = apiClient.get("/api/v1/portfolios/" + item.portfolioId());
            assertThat(response.status()).as("portfolio of %s, body: %s", item, response.body()).isEqualTo(200);
            assertThat(response.json().get("accountId").asString()).as("account of %s", item)
                    .isEqualTo(item.accountId().toString());
        }
    }

    /** The items of the last listing, in the order the service returned them. */
    private List<Item> listed() {
        ApiClient.Response response = apiClient.lastResponse();
        assertThat(response.status()).as("listing, body: %s", response.body()).isEqualTo(200);
        List<Item> items = new ArrayList<>();
        for (JsonNode node : response.json().get("investors")) {
            items.add(new Item(UUID.fromString(node.get("investorId").asString()), node.get("name").asString(),
                    UUID.fromString(node.get("accountId").asString()),
                    UUID.fromString(node.get("portfolioId").asString())));
        }
        return items;
    }

    private int positionOf(String knownAs) {
        UUID investorId = investors.get(knownAs).investorId();
        List<Item> listed = listed();
        for (int i = 0; i < listed.size(); i++) {
            if (listed.get(i).investorId().equals(investorId)) {
                return i;
            }
        }
        throw new AssertionError(knownAs + " is not listed");
    }

    private static Collator collator() {
        Collator collator = Collator.getInstance(Locale.ROOT);
        collator.setStrength(Collator.PRIMARY);
        return collator;
    }

    /** One listed investor. */
    private record Item(UUID investorId, String name, UUID accountId, UUID portfolioId) {
    }
}
