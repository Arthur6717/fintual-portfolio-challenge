package com.challenge.fintual.marketdata.infrastructure.pricing;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Joins Market Data's per-ticker futures into the synchronous result its ports return (NFR-003): callers never
 * see futures, and a failure is rethrown as the original exception, not wrapped.
 */
final class Futures {

    private Futures() {
    }

    /**
     * Waits for every future, then returns their values by key.
     *
     * @throws RuntimeException the first failure's original exception
     */
    static <T> Map<String, T> joinAll(Map<String, CompletableFuture<T>> futures) {
        try {
            CompletableFuture.allOf(futures.values().toArray(CompletableFuture[]::new)).join();
        } catch (CompletionException e) {
            throw unwrap(e);
        }
        Map<String, T> values = new HashMap<>();
        futures.forEach((key, future) -> values.put(key, future.join()));
        return values;
    }

    private static RuntimeException unwrap(Throwable failure) {
        Throwable cause = failure;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException) && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof RuntimeException runtime) {
            return runtime;
        }
        if (cause instanceof Error error) {
            throw error;
        }
        return new IllegalStateException(cause);
    }
}
