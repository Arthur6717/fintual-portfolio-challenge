package com.challenge.fintual.portfoliomanagement.application.ports.out;

import java.util.Set;

/** Market Data's stock catalog, by ticker only (FR-008). {@code GOVT} is never in it. */
public interface StockCatalog {

    /** The given tickers that are not in the catalog; empty when all are known. */
    Set<String> unknownOf(Set<String> tickers);
}
