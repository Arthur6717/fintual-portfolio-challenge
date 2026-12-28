package com.challenge.fintual.investors.application.usecases;

import com.challenge.fintual.investors.application.ports.in.InvestorList;
import com.challenge.fintual.investors.application.ports.in.InvestorSummary;
import com.challenge.fintual.investors.application.ports.in.ListInvestorsPort;
import com.challenge.fintual.investors.application.ports.in.ListInvestorsQuery;
import com.challenge.fintual.investors.application.ports.out.InvestorRepository;
import com.challenge.fintual.investors.domain.Investor;
import com.challenge.fintual.shared.domain.annotations.UseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Lists every investor with its account and portfolio ids (FR-013), seeded or created alike, in the FR-013
 * order. The order is a rule of this read, not an invariant of an investor, so it is applied here and the
 * repository stays a plain store (spec 002 research R2).
 *
 * <ul>
 *   <li><b>Name</b>: compared with {@code Collator.getInstance(Locale.ROOT)} at {@code PRIMARY} strength, so
 *       letter case and accents are ignored ("Álvaro" next to "Alberto", "ana" next to "Ana"). A new collator is
 *       built on every call: the JDK's {@code RuleBasedCollator.compare} is {@code synchronized}, so a shared one
 *       would make concurrent listings wait for each other (NFR-003).</li>
 *   <li><b>Id</b>, for equal names: compared as its canonical lowercase text, which is the order a client sees.
 *       {@code UUID.compareTo} is not used: it compares signed {@code long}s, so ids starting with {@code 8}–{@code f}
 *       would sort before ids starting with {@code 0}–{@code 7} (research R3).</li>
 * </ul>
 *
 * <p>A read: nothing is changed and no lock is taken. Names are personal data and are never logged; only the
 * number of investors is, at DEBUG (NFR-007, research R6).
 */
@UseCase
public class ListInvestorsUseCase implements ListInvestorsPort {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListInvestorsUseCase.class);

    private final InvestorRepository investors;

    public ListInvestorsUseCase(InvestorRepository investors) {
        this.investors = investors;
    }

    @Override
    public InvestorList listInvestors(ListInvestorsQuery query) {
        Collator collator = Collator.getInstance(Locale.ROOT);
        collator.setStrength(Collator.PRIMARY);
        Comparator<Investor> order = Comparator.comparing(Investor::name, collator)
                .thenComparing(investor -> investor.id().toString());
        List<InvestorSummary> listed = investors.findAll().stream()
                .sorted(order)
                .map(investor -> new InvestorSummary(investor.id(), investor.name(), investor.accountId(),
                        investor.portfolioId()))
                .toList();
        LOGGER.debug("Investors listed: count={}", listed.size());
        return new InvestorList(listed);
    }
}
