package com.challenge.fintual.portfoliomanagement.application.ports.in;

/**
 * The outcome of a processed order (FR-004). None of them is an error: a cancelled FILL_OR_KILL buy or a
 * partially filled IMMEDIATE_OR_CANCEL buy is a normal result (api.md, "Status codes and errors").
 */
public enum OrderStatus {
    FILLED,
    PARTIALLY_FILLED,
    CANCELLED
}
