package com.challenge.fintual.investors.application.ports.out;

import com.challenge.fintual.investors.domain.Investor;

import java.util.Optional;
import java.util.UUID;

/** The investors (FR-001). Investors are immutable, so they are stored and returned as they are. */
public interface InvestorRepository {

    void save(Investor investor);

    Optional<Investor> findById(UUID investorId);
}
