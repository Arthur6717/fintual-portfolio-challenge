package com.challenge.fintual.portfoliomanagement.application.ports.in;

/** How a buy handles a shortage of units (FR-004). Sells have no type. */
public enum OrderType {
    /** Every requested unit, or none: cancelled when fewer are available. */
    FILL_OR_KILL,
    /** As many of the requested units as are available, possibly none. */
    IMMEDIATE_OR_CANCEL
}
