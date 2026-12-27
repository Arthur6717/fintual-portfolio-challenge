package com.challenge.fintual.investors.infrastructure.persistence;

import com.challenge.fintual.investors.application.ports.out.InvestorRepository;
import com.challenge.fintual.investors.domain.Investor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * The investors, in memory (FR-001, NFR-001). Investors are immutable, so no copies are needed; the
 * {@link ConcurrentHashMap} makes concurrent creations safe (NFR-003).
 */
@Repository
public class InMemoryInvestorRepository implements InvestorRepository {

    private final ConcurrentMap<UUID, Investor> investors = new ConcurrentHashMap<>();

    @Override
    public void save(Investor investor) {
        investors.put(investor.id(), investor);
    }

    @Override
    public Optional<Investor> findById(UUID investorId) {
        return Optional.ofNullable(investors.get(investorId));
    }
}
