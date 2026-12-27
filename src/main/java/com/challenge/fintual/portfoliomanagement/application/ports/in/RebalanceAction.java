package com.challenge.fintual.portfoliomanagement.application.ports.in;

/** A suggested action of the rebalance report (FR-007), in report order: sells first. */
public enum RebalanceAction {
    SELL,
    BUY,
    /** No automatic action: a sell at a Moderate drop, or any suggestion at a Severe drop. */
    HOLD,
    /** Manual review: any suggestion at an Extreme drop. */
    REVIEW
}
