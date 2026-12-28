package com.challenge.fintual.investors.application.ports.out;

import java.math.BigDecimal;
import java.util.UUID;

/** Opens the investor's single account in Accounts (FR-002), through an ACL adapter. */
public interface AccountOpener {

    /**
     * @return the id of the account opened
     */
    UUID open(UUID investorId, BigDecimal initialBalance);
}
