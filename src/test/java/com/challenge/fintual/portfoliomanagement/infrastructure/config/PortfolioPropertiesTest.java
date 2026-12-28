package com.challenge.fintual.portfoliomanagement.infrastructure.config;

import com.challenge.fintual.portfoliomanagement.domain.RebalanceThresholds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NFR-009 and spec US4 scenario 13: every invalid {@code portfolio.rebalance} value of contracts/configuration.md
 * fails at startup; the defaults of {@code application.yaml} bind and reach the use cases as thresholds.
 */
class PortfolioPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void shouldBindTheDefaultsAndExposeThemAsThresholdsWhenTheValuesAreValid() {
        contextRunner.withPropertyValues(values("5.00", "7.00", "13.00", "20.00")).run(context -> {
            assertThat(context).hasNotFailed();
            RebalanceThresholds thresholds = context.getBean(PortfolioRebalanceSettings.class).thresholds();
            assertThat(thresholds).isEqualTo(new RebalanceThresholds(new BigDecimal("5.00"),
                    new BigDecimal("7.00"), new BigDecimal("13.00"), new BigDecimal("20.00")));
        });
    }

    @Test
    void shouldStartWhenTheBandIsZeroAndTheLevelsReachTheLimits() {
        contextRunner.withPropertyValues(values("0", "0", "50", "100")).run(context -> assertThat(context).hasNotFailed());
    }

    @ParameterizedTest(name = "band {0}, levels {1} / {2} / {3}")
    @CsvSource({
            "5.00, 13.00, 7.00, 20.00",     // levels not ascending
            "5.00, 7.00, 13.00, 13.00",     // severe equals extreme
            "5.00, 7.00, 20.00, 13.00",     // extreme below severe
            "-0.01, 7.00, 13.00, 20.00",    // negative band
            "100.01, 7.00, 13.00, 20.00",   // band above 100
            "5.00, -1.00, 13.00, 20.00",    // negative level
            "5.00, 7.00, 13.00, 100.01",    // level above 100
            "5.001, 7.00, 13.00, 20.00",    // band with 3 decimals
            "5.00, 7.005, 13.00, 20.00"})   // level with 3 decimals
    void shouldFailAtStartupWhenTheRebalanceSettingsAreInvalid(String band, String moderate, String severe,
                                                               String extreme) {
        contextRunner.withPropertyValues(values(band, moderate, severe, extreme))
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shouldFailAtStartupWhenTheRebalanceSettingsAreMissing() {
        contextRunner.run(context -> assertThat(context).hasFailed());
        contextRunner.withPropertyValues("portfolio.rebalance.tolerance-band=5.00")
                .run(context -> assertThat(context).hasFailed());
    }

    private static String[] values(String band, String moderate, String severe, String extreme) {
        return new String[]{
                "portfolio.rebalance.tolerance-band=" + band,
                "portfolio.rebalance.price-drop-levels.moderate=" + moderate,
                "portfolio.rebalance.price-drop-levels.severe=" + severe,
                "portfolio.rebalance.price-drop-levels.extreme=" + extreme};
    }

    @EnableConfigurationProperties(PortfolioProperties.class)
    static class PropertiesConfiguration {

        @Bean
        PortfolioRebalanceSettings portfolioRebalanceSettings(PortfolioProperties properties) {
            return new PortfolioRebalanceSettings(properties);
        }
    }
}
