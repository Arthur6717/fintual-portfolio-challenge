package com.challenge.fintual.portfoliomanagement.infrastructure.config;

import com.challenge.fintual.portfoliomanagement.application.ports.out.RebalanceSettings;
import com.challenge.fintual.portfoliomanagement.domain.RebalanceThresholds;
import org.springframework.stereotype.Component;

/**
 * {@link RebalanceSettings} from the validated {@link PortfolioProperties} (NFR-009): the use case reads the
 * thresholds through this port and passes them to the domain as plain values (architecture.md,
 * "Configuration"). Built once, since configuration does not change while the service runs.
 */
@Component
public class PortfolioRebalanceSettings implements RebalanceSettings {

    private final RebalanceThresholds thresholds;

    public PortfolioRebalanceSettings(PortfolioProperties properties) {
        PortfolioProperties.Rebalance rebalance = properties.rebalance();
        PortfolioProperties.PriceDropLevels levels = rebalance.priceDropLevels();
        this.thresholds = new RebalanceThresholds(rebalance.toleranceBand(), levels.moderate(), levels.severe(),
                levels.extreme());
    }

    @Override
    public RebalanceThresholds thresholds() {
        return thresholds;
    }
}
