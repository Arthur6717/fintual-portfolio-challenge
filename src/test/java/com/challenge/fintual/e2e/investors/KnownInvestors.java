package com.challenge.fintual.e2e.investors;

import io.cucumber.spring.ScenarioScope;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The investors created in the current scenario, by the name the feature gives them, so steps of any context
 * (deposits, portfolio view, orders) can refer to "the account of Ana".
 *
 * <p>Scenario scoped, like {@code ApiClient}: every scenario starts with none.
 */
@ScenarioScope
public class KnownInvestors {

    private final Map<String, Ids> byName = new HashMap<>();

    public void remember(String name, Ids ids) {
        byName.put(name, ids);
    }

    /**
     * @throws IllegalStateException if no investor with that name was created in this scenario
     */
    public Ids get(String name) {
        Ids ids = byName.get(name);
        if (ids == null) {
            throw new IllegalStateException("No investor named " + name + " was created in this scenario");
        }
        return ids;
    }

    /** The three ids returned when an investor is created (FR-001). */
    public record Ids(UUID investorId, UUID accountId, UUID portfolioId) {
    }
}
