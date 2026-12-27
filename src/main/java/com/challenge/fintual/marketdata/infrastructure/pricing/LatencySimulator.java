package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.LatencyRange;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Simulates the latency of an external service by sleeping (NFR-002, NFR-003): a uniform random time in a
 * {@code {min, max}} range of milliseconds. Meant to run on virtual threads, where a sleep costs no platform
 * thread.
 *
 * <p>The latency is timing, not data, so it is not drawn from the simulation seed. Tests replace this class to
 * remove or count the waits.
 */
@Component
public class LatencySimulator {

    /**
     * Sleeps a uniform random time in {@code [range.min(), range.max()]} milliseconds.
     *
     * @throws IllegalStateException if the thread is interrupted while sleeping (its interrupt flag is kept)
     */
    public void simulate(LatencyRange range) {
        long millis = range.min() == range.max()
                ? range.min()
                : ThreadLocalRandom.current().nextLong(range.min(), range.max() + 1);
        if (millis == 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while simulating a latency of " + millis + " ms", e);
        }
    }
}
