package com.challenge.fintual.entrypoints.jobs.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NFR-009 and spec US5 scenario 6: every invalid {@code seeding} value of contracts/configuration.md fails at
 * startup; the defaults of {@code application.yaml} bind. The cross-context rules (units per stock, catalog size)
 * need Market Data and are checked by {@code StartupDataSeeder} (see {@code StartupDataSeederTest}).
 */
class SeedingPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void shouldBindTheDefaultsWhenTheValuesAreValid() {
        contextRunner.withPropertyValues(values("10", "10000.00", "100000.00", "2", "5", "1", "5")).run(context -> {
            assertThat(context).hasNotFailed();
            SeedingProperties properties = context.getBean(SeedingProperties.class);
            assertThat(properties.investors()).isEqualTo(10);
            assertThat(properties.initialBalance().min()).isEqualByComparingTo(new BigDecimal("10000.00"));
            assertThat(properties.initialBalance().max()).isEqualByComparingTo(new BigDecimal("100000.00"));
            assertThat(properties.holdingsPerInvestor()).isEqualTo(new SeedingProperties.Range(2, 5));
            assertThat(properties.unitsPerHolding()).isEqualTo(new SeedingProperties.Range(1, 5));
        });
    }

    @Test
    void shouldStartWhenTheValuesReachTheLimits() {
        contextRunner.withPropertyValues(values("0", "0", "0", "1", "1", "1", "1"))
                .run(context -> assertThat(context).hasNotFailed());
        contextRunner.withPropertyValues(values("3", "5.5", "5.50", "4", "4", "2", "2"))
                .run(context -> assertThat(context).hasNotFailed());
    }

    @ParameterizedTest(name = "investors {0}, balance {1}–{2}, holdings {3}–{4}, units {5}–{6}")
    @CsvSource({
            "-1, 10000.00, 100000.00, 2, 5, 1, 5",      // negative investors
            "10, -0.01, 100000.00, 2, 5, 1, 5",         // negative minimum balance
            "10, 100000.00, 10000.00, 2, 5, 1, 5",      // balance min > max
            "10, 10000.001, 100000.00, 2, 5, 1, 5",     // balance min with 3 decimals
            "10, 10000.00, 100000.005, 2, 5, 1, 5",     // balance max with 3 decimals
            "10, 10000.00, 100000.00, 0, 5, 1, 5",      // no holdings
            "10, 10000.00, 100000.00, 5, 2, 1, 5",      // holdings min > max
            "10, 10000.00, 100000.00, 2, 5, 0, 5",      // holdings of 0 units
            "10, 10000.00, 100000.00, 2, 5, 5, 1"})     // units min > max
    void shouldFailAtStartupWhenTheSeedingSettingsAreInvalid(String investors, String balanceMin,
                                                             String balanceMax, String holdingsMin,
                                                             String holdingsMax, String unitsMin, String unitsMax) {
        contextRunner.withPropertyValues(values(investors, balanceMin, balanceMax, holdingsMin, holdingsMax,
                        unitsMin, unitsMax))
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shouldFailAtStartupWhenTheSeedingSettingsAreMissing() {
        contextRunner.run(context -> assertThat(context).hasFailed());
        contextRunner.withPropertyValues("seeding.investors=10", "seeding.initial-balance.min=0")
                .run(context -> assertThat(context).hasFailed());
    }

    private static String[] values(String investors, String balanceMin, String balanceMax, String holdingsMin,
                                   String holdingsMax, String unitsMin, String unitsMax) {
        return new String[]{
                "seeding.investors=" + investors,
                "seeding.initial-balance.min=" + balanceMin,
                "seeding.initial-balance.max=" + balanceMax,
                "seeding.holdings-per-investor.min=" + holdingsMin,
                "seeding.holdings-per-investor.max=" + holdingsMax,
                "seeding.units-per-holding.min=" + unitsMin,
                "seeding.units-per-holding.max=" + unitsMax};
    }

    @EnableConfigurationProperties(SeedingProperties.class)
    static class PropertiesConfiguration {
    }
}
