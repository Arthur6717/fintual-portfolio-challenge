package com.challenge.fintual.e2e.marketdata;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Test beans of the e2e Market Data, imported by {@code CucumberSpringConfiguration}. As a
 * {@link TestConfiguration} it is never picked up by component scanning, so no other test context sees it.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MarketDataTestConfiguration {

    /** Takes precedence over the random variation source, which stays registered but unused. */
    @Bean
    @Primary
    public FixedPriceVariationSource fixedPriceVariationSource() {
        return new FixedPriceVariationSource();
    }
}
