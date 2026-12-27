package com.challenge.fintual.accounts.application.ports.out;

import com.challenge.fintual.accounts.domain.Deposit;

import java.util.List;
import java.util.UUID;

/** The minimal in-memory records of every deposit (FR-012). Deposits are immutable. */
public interface DepositRepository {

    void save(Deposit deposit);

    /** The account's deposits, oldest first. */
    List<Deposit> findByAccountId(UUID accountId);
}
