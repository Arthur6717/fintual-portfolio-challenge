package com.challenge.fintual.investors.domain;

import com.challenge.fintual.investors.domain.exceptions.InvalidInvestorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** FR-001: an investor has a non-blank name and refers to its account and portfolio by id. */
class InvestorTest {

    @Test
    void shouldKeepTheTrimmedNameAndTheIdsWhenCreated() {
        UUID id = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID portfolioId = UUID.randomUUID();

        Investor investor = Investor.create(id, "  Ana ", accountId, portfolioId);

        assertThat(investor.id()).isEqualTo(id);
        assertThat(investor.name()).isEqualTo("Ana");
        assertThat(investor.accountId()).isEqualTo(accountId);
        assertThat(investor.portfolioId()).isEqualTo(portfolioId);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\t"})
    void shouldRejectTheNameWhenItIsBlank(String name) {
        assertThatThrownBy(() -> Investor.validName(name)).isInstanceOf(InvalidInvestorException.class);
        assertThatThrownBy(() -> Investor.create(UUID.randomUUID(), name, UUID.randomUUID(), UUID.randomUUID()))
                .isInstanceOf(InvalidInvestorException.class);
    }

    @Test
    void shouldReturnTheTrimmedNameWhenTheNameIsValid() {
        assertThat(Investor.validName(" Ana ")).isEqualTo("Ana");
    }
}
