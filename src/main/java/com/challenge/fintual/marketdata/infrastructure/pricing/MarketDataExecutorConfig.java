package com.challenge.fintual.marketdata.infrastructure.pricing;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The executor of Market Data's parallel lookups (NFR-003; research R5): one virtual thread per task, since
 * every task mostly waits on a simulated latency. Owned by Market Data's infrastructure, the only place that
 * may parallelize (architecture.md, "Parallel execution"), and closed on shutdown.
 */
@Configuration(proxyBeanMethods = false)
public class MarketDataExecutorConfig {

    @Bean(destroyMethod = "close")
    public ExecutorService marketDataExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
