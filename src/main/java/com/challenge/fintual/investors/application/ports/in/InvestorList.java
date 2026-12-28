package com.challenge.fintual.investors.application.ports.in;

import java.util.List;

/**
 * @param investors every investor, in the FR-013 order (by name ignoring letter case and accents, then by id as
 *                  text); empty when there are none
 */
public record InvestorList(List<InvestorSummary> investors) {

    public InvestorList {
        investors = List.copyOf(investors);
    }
}
