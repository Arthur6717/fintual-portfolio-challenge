package com.challenge.fintual.e2e.seeding;

import com.challenge.fintual.marketdata.application.ports.in.Availability;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityPort;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import com.challenge.fintual.marketdata.application.ports.in.ListStocksPort;
import com.challenge.fintual.marketdata.application.ports.in.ListStocksQuery;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;

import java.util.HashSet;
import java.util.Map;

/**
 * The units available of every catalog stock right after the startup seeding, read through Market Data's
 * {@link GetStockAvailabilityPort} (spec US5 scenario 3).
 *
 * <p>Units are shared by every scenario and feature, and most of them buy without selling back, so the units
 * seen when the seeding feature runs no longer show only the seeding. {@link ApplicationReadyEvent} is
 * published after every {@code ApplicationRunner} (the seeder included) and before the first scenario, so
 * this snapshot holds exactly what the seeding left. Registered by {@code CucumberSpringConfiguration}.
 */
public class AvailabilityAfterSeeding implements ApplicationListener<ApplicationReadyEvent> {

    private final ListStocksPort listStocks;
    private final GetStockAvailabilityPort getStockAvailability;
    private volatile Map<String, Availability> snapshot;

    public AvailabilityAfterSeeding(ListStocksPort listStocks, GetStockAvailabilityPort getStockAvailability) {
        this.listStocks = listStocks;
        this.getStockAvailability = getStockAvailability;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        GetStockAvailabilityQuery everyStock = new GetStockAvailabilityQuery(
                new HashSet<>(listStocks.listStocks(new ListStocksQuery()).tickers()));
        snapshot = getStockAvailability.getStockAvailability(everyStock).items();
    }

    /**
     * @throws IllegalStateException if the application never became ready
     */
    public Map<String, Availability> snapshot() {
        if (snapshot == null) {
            throw new IllegalStateException("The application is not ready yet: no availability was noted");
        }
        return snapshot;
    }
}
