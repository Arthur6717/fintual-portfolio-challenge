package com.challenge.fintual.portfoliomanagement.application.usecases;

import com.challenge.fintual.accounts.application.ports.in.DepositCommand;
import com.challenge.fintual.accounts.application.ports.in.OpenAccountCommand;
import com.challenge.fintual.accounts.application.usecases.DecreaseBalanceUseCase;
import com.challenge.fintual.accounts.application.usecases.DepositUseCase;
import com.challenge.fintual.accounts.application.usecases.GetBalanceUseCase;
import com.challenge.fintual.accounts.application.usecases.IncreaseBalanceUseCase;
import com.challenge.fintual.accounts.application.usecases.OpenAccountUseCase;
import com.challenge.fintual.accounts.infrastructure.persistence.InMemoryAccountRepository;
import com.challenge.fintual.accounts.infrastructure.persistence.InMemoryDepositRepository;
import com.challenge.fintual.marketdata.application.ports.in.GetStockAvailabilityQuery;
import com.challenge.fintual.marketdata.application.usecases.FindStocksUseCase;
import com.challenge.fintual.marketdata.application.usecases.GetStockAvailabilityUseCase;
import com.challenge.fintual.marketdata.application.usecases.ReserveUnitsUseCase;
import com.challenge.fintual.marketdata.application.usecases.ReturnUnitsUseCase;
import com.challenge.fintual.marketdata.infrastructure.persistence.InMemoryStockAvailabilityRepository;
import com.challenge.fintual.marketdata.testsupport.FixedStockCatalog;
import com.challenge.fintual.marketdata.testsupport.MarketDataPropertiesFixture;
import com.challenge.fintual.portfoliomanagement.application.ports.in.BuyStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.CreatePortfolioCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.in.GetPortfolioQuery;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderResult;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderStatus;
import com.challenge.fintual.portfoliomanagement.application.ports.in.OrderType;
import com.challenge.fintual.portfoliomanagement.application.ports.in.PortfolioView;
import com.challenge.fintual.portfoliomanagement.application.ports.in.SellStocksCommand;
import com.challenge.fintual.portfoliomanagement.application.ports.out.CurrentPriceProvider;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientFundsException;
import com.challenge.fintual.portfoliomanagement.domain.exceptions.InsufficientHoldingsException;
import com.challenge.fintual.portfoliomanagement.infrastructure.acl.AccountsAccountBalances;
import com.challenge.fintual.portfoliomanagement.infrastructure.acl.MarketDataStockCatalog;
import com.challenge.fintual.portfoliomanagement.infrastructure.acl.MarketDataStockUnits;
import com.challenge.fintual.portfoliomanagement.infrastructure.concurrency.ReentrantLockAccountLocks;
import com.challenge.fintual.portfoliomanagement.infrastructure.persistence.InMemoryPortfolioRepository;
import com.challenge.fintual.shared.domain.exceptions.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Money and units under concurrency ({@code testing.md}, "Mandatory cases"; FR-004, FR-010, NFR-003), with the
 * real in-memory adapters of Accounts, Market Data and Portfolio Management wired through the real ACL adapters.
 * Only the current prices are stubbed (a fixed 100.00), so no latency is involved.
 *
 * <p>Every test runs under a timeout, so a deadlock shows up as a failure.
 */
@Timeout(value = 20, unit = TimeUnit.SECONDS)
class OrdersConcurrencyTest {

    private static final BigDecimal PRICE = new BigDecimal("100.00");
    private static final long MAX_UNITS = 100;

    // Accounts
    private final InMemoryAccountRepository accountRepository = new InMemoryAccountRepository();
    private final OpenAccountUseCase openAccount = new OpenAccountUseCase(accountRepository);
    private final GetBalanceUseCase getBalance = new GetBalanceUseCase(accountRepository);
    private final DepositUseCase deposit =
            new DepositUseCase(accountRepository, new InMemoryDepositRepository(), Clock.systemUTC());

    // Market Data
    private final FixedStockCatalog stockCatalog = new FixedStockCatalog("AAPL", "MSFT");
    private final InMemoryStockAvailabilityRepository availability = new InMemoryStockAvailabilityRepository(
            stockCatalog, MarketDataPropertiesFixture.defaults().maxUnitsPerStock(MAX_UNITS).build());
    private final GetStockAvailabilityUseCase getAvailability =
            new GetStockAvailabilityUseCase(stockCatalog, availability);

    // Portfolio Management, wired through its real ACL adapters
    private final InMemoryPortfolioRepository portfolios = new InMemoryPortfolioRepository();
    private final AccountsAccountBalances balances = new AccountsAccountBalances(getBalance,
            new DecreaseBalanceUseCase(accountRepository), new IncreaseBalanceUseCase(accountRepository));
    private final ReentrantLockAccountLocks locks = new ReentrantLockAccountLocks();
    private final CurrentPriceProvider prices = tickers -> tickers.stream()
            .collect(Collectors.toMap(Function.identity(), ticker -> PRICE));
    private final MarketDataStockUnits units = new MarketDataStockUnits(getAvailability,
            new ReserveUnitsUseCase(stockCatalog, availability), new ReturnUnitsUseCase(stockCatalog, availability));
    private final MarketDataStockCatalog catalog = new MarketDataStockCatalog(new FindStocksUseCase(stockCatalog));
    private final BuyStocksUseCase buy = new BuyStocksUseCase(portfolios, balances, locks, prices, units, catalog);
    private final SellStocksUseCase sell = new SellStocksUseCase(portfolios, balances, locks, prices, units, catalog);
    private final CreatePortfolioUseCase createPortfolio = new CreatePortfolioUseCase(portfolios);
    private final GetPortfolioUseCase getPortfolio = new GetPortfolioUseCase(portfolios, balances, locks);

    @Test
    void shouldExecuteExactlyOneWhenTwoConcurrentBuysOnOneAccountEachCostMoreThanHalfTheBalance()
            throws Exception {
        Investor ana = investor("1000.00");

        List<Outcome> outcomes = runConcurrently(2, i ->
                () -> buy.buyStocks(new BuyStocksCommand(ana.portfolioId, "AAPL", 6, OrderType.FILL_OR_KILL)));

        assertThat(outcomes).filteredOn(Outcome::filled).hasSize(1);
        assertThat(outcomes).filteredOn(o -> o.error() instanceof InsufficientFundsException).hasSize(1);
        assertThat(balanceOf(ana)).isEqualTo(new BigDecimal("400.00"));
        assertThat(heldBy(ana, "AAPL")).isEqualTo(6);
        assertThat(available("AAPL")).isEqualTo(MAX_UNITS - 6);
    }

    @Test
    void shouldNeverOverspendWhenManyBuysOnOneAccountRunConcurrently() throws Exception {
        Investor ana = investor("1000.00");

        List<Outcome> outcomes = runConcurrently(30, i ->
                () -> buy.buyStocks(new BuyStocksCommand(ana.portfolioId, "AAPL", 1, OrderType.IMMEDIATE_OR_CANCEL)));

        assertThat(outcomes).filteredOn(Outcome::filled).hasSize(10);
        assertThat(outcomes).filteredOn(o -> o.error() instanceof InsufficientFundsException).hasSize(20);
        assertThat(balanceOf(ana)).isEqualTo(new BigDecimal("0.00"));
        assertThat(heldBy(ana, "AAPL")).isEqualTo(10);
        assertThat(available("AAPL")).isEqualTo(MAX_UNITS - 10);
    }

    @Test
    void shouldNeverSellMoreThanHeldWhenConcurrentSellsRunOnOneAccount() throws Exception {
        Investor ana = investor("1000.00");
        buy.buyStocks(new BuyStocksCommand(ana.portfolioId, "AAPL", 10, OrderType.FILL_OR_KILL));

        List<Outcome> outcomes = runConcurrently(5, i ->
                () -> sell.sellStocks(new SellStocksCommand(ana.portfolioId, "AAPL", 3)));

        assertThat(outcomes).filteredOn(Outcome::filled).hasSize(3);
        assertThat(outcomes).filteredOn(o -> o.error() instanceof InsufficientHoldingsException).hasSize(2);
        assertThat(heldBy(ana, "AAPL")).isEqualTo(1);
        assertThat(balanceOf(ana)).isEqualTo(new BigDecimal("900.00"));
        assertThat(available("AAPL")).isEqualTo(MAX_UNITS - 1);
    }

    @Test
    void shouldFillAllOrNothingAndNeverExceedTheUnitsWhenFillOrKillBuysFromManyAccountsRunConcurrently()
            throws Exception {
        List<Investor> investors = investors(10, "10000.00");

        List<Outcome> outcomes = runConcurrently(10, i -> () -> buy.buyStocks(
                new BuyStocksCommand(investors.get(i).portfolioId, "MSFT", 15, OrderType.FILL_OR_KILL)));

        assertThat(outcomes).filteredOn(Outcome::filled).hasSize(6);
        assertThat(outcomes).filteredOn(o -> o.status() == OrderStatus.CANCELLED).hasSize(4);
        assertThat(outcomes).allSatisfy(o -> assertThat(o.error()).isNull());
        assertThat(available("MSFT")).isEqualTo(MAX_UNITS - 90);
        assertEveryInvestorPaidForWhatTheyGot(investors, "MSFT", "10000.00");
    }

    @Test
    void shouldFillPartiallyAndNeverExceedTheUnitsWhenImmediateOrCancelBuysFromManyAccountsRunConcurrently()
            throws Exception {
        List<Investor> investors = investors(10, "10000.00");

        List<Outcome> outcomes = runConcurrently(10, i -> () -> buy.buyStocks(
                new BuyStocksCommand(investors.get(i).portfolioId, "MSFT", 15, OrderType.IMMEDIATE_OR_CANCEL)));

        assertThat(outcomes).allSatisfy(o -> assertThat(o.error()).isNull());
        assertThat(outcomes.stream().mapToLong(o -> o.result().executedQuantity()).sum()).isEqualTo(MAX_UNITS);
        assertThat(outcomes).filteredOn(Outcome::filled).hasSizeLessThanOrEqualTo(6);
        assertThat(available("MSFT")).isZero();
        assertEveryInvestorPaidForWhatTheyGot(investors, "MSFT", "10000.00");
    }

    @Test
    void shouldLoseNoUpdateWhenDepositsAndBuysRunConcurrentlyOnOneAccount() throws Exception {
        Investor ana = investor("10000.00");

        List<Outcome> outcomes = runConcurrently(100, i -> i % 2 == 0
                ? () -> {
                    deposit.deposit(new DepositCommand(ana.accountId, new BigDecimal("10.00")));
                    return null;
                }
                : () -> buy.buyStocks(new BuyStocksCommand(ana.portfolioId, "AAPL", 1, OrderType.FILL_OR_KILL)));

        assertThat(outcomes).allSatisfy(o -> assertThat(o.error()).isNull());
        // 10000.00 + 50 × 10.00 − 50 × 100.00
        assertThat(balanceOf(ana)).isEqualTo(new BigDecimal("5500.00"));
        assertThat(heldBy(ana, "AAPL")).isEqualTo(50);
        assertThat(available("AAPL")).isEqualTo(MAX_UNITS - 50);
    }

    @Test
    void shouldMatchEveryReservationWithItsPaymentWhenBuysAndSellsFromManyAccountsRunConcurrently()
            throws Exception {
        List<Investor> investors = investors(8, "5000.00");
        for (Investor investor : investors) {
            buy.buyStocks(new BuyStocksCommand(investor.portfolioId, "AAPL", 5, OrderType.FILL_OR_KILL));
        }

        List<Outcome> outcomes = runConcurrently(80, i -> {
            Investor investor = investors.get(i % investors.size());
            return switch (i % 3) {
                case 0 -> () -> sell.sellStocks(new SellStocksCommand(investor.portfolioId, "AAPL", 2));
                case 1 -> () -> buy.buyStocks(
                        new BuyStocksCommand(investor.portfolioId, "AAPL", 4, OrderType.IMMEDIATE_OR_CANCEL));
                default -> () -> buy.buyStocks(
                        new BuyStocksCommand(investor.portfolioId, "AAPL", 3, OrderType.FILL_OR_KILL));
            };
        });

        assertThat(outcomes).as("only business rejections are expected")
                .allSatisfy(o -> assertThat(o.error()).satisfiesAnyOf(
                        error -> assertThat(error).isNull(),
                        error -> assertThat(error).isInstanceOf(DomainException.class)));
        assertEveryInvestorPaidForWhatTheyGot(investors, "AAPL", "5000.00");
    }

    // --- helpers ---

    /**
     * Each investor's balance is the initial one minus the cost of what they hold, and the units missing from
     * the market are exactly the units held: no unit is reserved without being paid for, and none is lost.
     */
    private void assertEveryInvestorPaidForWhatTheyGot(List<Investor> investors, String ticker, String initial) {
        long totalHeld = 0;
        for (Investor investor : investors) {
            long held = heldBy(investor, ticker);
            totalHeld += held;
            assertThat(balanceOf(investor))
                    .as("balance of an investor holding %d %s", held, ticker)
                    .isEqualTo(new BigDecimal(initial).subtract(PRICE.multiply(BigDecimal.valueOf(held))));
        }
        assertThat(available(ticker)).isEqualTo(MAX_UNITS - totalHeld);
    }

    private Investor investor(String initialBalance) {
        UUID accountId = openAccount.openAccount(
                new OpenAccountCommand(UUID.randomUUID(), new BigDecimal(initialBalance))).accountId();
        UUID portfolioId = createPortfolio.createPortfolio(new CreatePortfolioCommand(accountId)).portfolioId();
        return new Investor(accountId, portfolioId);
    }

    private List<Investor> investors(int count, String initialBalance) {
        List<Investor> investors = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            investors.add(investor(initialBalance));
        }
        return investors;
    }

    private BigDecimal balanceOf(Investor investor) {
        return getPortfolio.getPortfolio(new GetPortfolioQuery(investor.portfolioId)).govtBalance();
    }

    private long heldBy(Investor investor, String ticker) {
        PortfolioView view = getPortfolio.getPortfolio(new GetPortfolioQuery(investor.portfolioId));
        return view.holdings().stream().filter(h -> h.ticker().equals(ticker)).mapToLong(h -> h.quantity()).sum();
    }

    private long available(String ticker) {
        return getAvailability.getStockAvailability(
                new GetStockAvailabilityQuery(Set.of(ticker)))
                .items().get(ticker).available();
    }

    /** Starts {@code count} tasks at once and waits for all of them, keeping each result or error. */
    private static List<Outcome> runConcurrently(int count, Function<Integer, Callable<OrderResult>> task)
            throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<OrderResult>> futures = new ArrayList<>();
        List<Outcome> outcomes = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(16)) {
            for (int i = 0; i < count; i++) {
                Callable<OrderResult> callable = task.apply(i);
                futures.add(executor.submit(() -> {
                    start.await();
                    return callable.call();
                }));
            }
            start.countDown();
            for (Future<OrderResult> future : futures) {
                try {
                    outcomes.add(new Outcome(future.get(10, TimeUnit.SECONDS), null));
                } catch (ExecutionException e) {
                    outcomes.add(new Outcome(null, e.getCause()));
                } catch (TimeoutException e) {
                    throw new AssertionError("A concurrent order did not finish: possible deadlock", e);
                }
            }
        }
        return outcomes;
    }

    private record Investor(UUID accountId, UUID portfolioId) {
    }

    private record Outcome(OrderResult result, Throwable error) {

        boolean filled() {
            return result != null && result.status() == OrderStatus.FILLED;
        }

        OrderStatus status() {
            return result == null ? null : result.status();
        }
    }
}
