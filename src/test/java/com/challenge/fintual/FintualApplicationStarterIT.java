package com.challenge.fintual;

import com.challenge.fintual.entrypoints.jobs.StartupDataSeeder;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioPort;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioQuery;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The full application context starts with the default {@code application.yaml} (no profile), so every
 * configuration record validates its default values (NFR-009) and the startup data seeding runs (NFR-008).
 */
@SpringBootTest
class FintualApplicationStarterIT {

    // Field injection is the standard way to receive beans in a Spring test; production code uses constructors.
    @Autowired
    private ApplicationContext context;
    @Autowired
    private StartupDataSeeder seeder;
    @Autowired
    private GetPortfolioPort getPortfolio;

    @Test
    void shouldLoadTheFullContextAndSeedWhenUsingTheDefaultConfiguration() {
        assertThat(context.getBeansWithAnnotation(UseCase.class)).isNotEmpty();
        assertThat(seeder.seededInvestors()).hasSize(10);
        seeder.seededInvestors().forEach(investor -> assertThat(
                getPortfolio.getPortfolio(new GetPortfolioQuery(investor.portfolioId())).holdings())
                .hasSizeBetween(2, 5));
    }
}
