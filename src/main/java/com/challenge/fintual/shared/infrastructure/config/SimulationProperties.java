package com.challenge.fintual.shared.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Objects;
import java.util.Random;

/**
 * Randomness of the whole simulation ({@code simulation.*} in {@code application.yaml}; NFR-009, research R10).
 *
 * <p>Every consumer (price history, current-price variations, seeding) asks for its own {@link Random} by
 * purpose, so their streams are independent: adding a draw in one never shifts the values of another.
 * With {@code random-seed} set, each stream is seeded from that seed mixed with a salt derived from the
 * purpose, so runs are repeatable (NFR-008, SC-007). Left empty, each stream is unseeded and every start
 * differs.
 *
 * @param randomSeed the seed of every stream, or {@code null} for fresh randomness on every start
 */
@ConfigurationProperties("simulation")
public record SimulationProperties(Long randomSeed) {

    /** 64-bit golden ratio, used to spread the purpose salt over every bit of the seed. */
    private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

    /**
     * A new, independent random stream for one purpose (e.g. {@code "seeding"}). Each call returns a new
     * instance; {@link Random} is thread-safe, but callers should keep one instance per purpose so the
     * sequence stays repeatable.
     *
     * @param purpose a stable name of the consumer
     */
    public Random randomFor(String purpose) {
        Objects.requireNonNull(purpose, "purpose");
        if (purpose.isBlank()) {
            throw new IllegalArgumentException("purpose must not be blank");
        }
        if (randomSeed == null) {
            return new Random();
        }
        // String.hashCode() is specified by the JLS, so the salt is stable across JVMs and runs.
        return new Random(mix(randomSeed ^ (purpose.hashCode() * GOLDEN_GAMMA)));
    }

    /** SplitMix64 finalizer: nearby inputs give unrelated seeds. */
    private static long mix(long value) {
        long z = value;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
