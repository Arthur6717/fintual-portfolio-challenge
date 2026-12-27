package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.portfoliomanagement.application.ports.in.CreatePortfolioCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.CreatedPortfolio;
import com.challenge.fintual.portfoliomanagement.application.ports.out.PortfolioRepository;
import com.challenge.fintual.portfoliomanagement.domain.Portfolio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

/** FR-003: a new account gets one empty portfolio. */
@ExtendWith(MockitoExtension.class)
class CreatePortfolioUseCaseTest {

    @Mock
    private PortfolioRepository portfolios;

    @Test
    void shouldSaveAnEmptyPortfolioForTheAccountWhenCreated() {
        UUID accountId = UUID.randomUUID();

        CreatedPortfolio created = new CreatePortfolioUseCase(portfolios)
                .createPortfolio(new CreatePortfolioCommand(accountId));

        ArgumentCaptor<Portfolio> saved = ArgumentCaptor.forClass(Portfolio.class);
        verify(portfolios).save(saved.capture());
        assertThat(saved.getValue().id()).isEqualTo(created.portfolioId());
        assertThat(saved.getValue().accountId()).isEqualTo(accountId);
        assertThat(saved.getValue().holdings()).isEmpty();
    }
}
