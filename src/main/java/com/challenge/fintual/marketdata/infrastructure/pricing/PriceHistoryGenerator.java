package com.challenge.fintual.marketdata.infrastructure.pricing;

import com.challenge.fintual.marketdata.application.ports.out.StockCatalogRepository;
import com.challenge.fintual.marketdata.domain.DailyClose;
import com.challenge.fintual.marketdata.domain.PriceHistory;
import com.challenge.fintual.marketdata.domain.Stock;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.DecimalRange;
import com.challenge.fintual.marketdata.infrastructure.config.MarketDataProperties.PriceHistorySettings;
import com.challenge.fintual.shared.domain.Amounts;
import com.challenge.fintual.shared.infrastructure.config.SimulationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;

/**
 * Generates the daily closing price history of every catalog stock at startup (NFR-002; research R3).
 *
 * <ul>
 *   <li>Span: one close per calendar day for the 3 months ending the day before today (spec assumption
 *       "History span"), from the injected {@link Clock}.</li>
 *   <li>First close: uniform in cents within {@code starting-price}.</li>
 *   <li>Each next close: {@code max(min-close, truncate(previous × (100 + v) / 100))}, with {@code v} uniform in
 *       hundredths of a percent within {@code daily-variation-percent}; truncated, never rounded (FR-005).</li>
 * </ul>
 *
 * <p>Tickers are generated in catalog order from one dedicated random stream, so a fixed
 * {@code simulation.random-seed} gives the same history on every start (NFR-009).
 */
@Component
public class PriceHistoryGenerator {

    static final String RANDOM_PURPOSE = "price-history";

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final StockCatalogRepository catalog;
    private final PriceHistorySettings settings;
    private final SimulationProperties simulation;
    private final Clock clock;

    public PriceHistoryGenerator(StockCatalogRepository catalog, MarketDataProperties properties,
                                 SimulationProperties simulation, Clock clock) {
        this.catalog = catalog;
        this.settings = properties.priceHistory();
        this.simulation = simulation;
        this.clock = clock;
    }

    /** A new history for every catalog stock, in catalog order. */
    public List<PriceHistory> generate() {
        Random random = simulation.randomFor(RANDOM_PURPOSE);
        LocalDate last = LocalDate.now(clock).minusDays(1);
        LocalDate first = last.minusMonths(3).plusDays(1);
        List<PriceHistory> histories = new ArrayList<>();
        for (Stock stock : catalog.findAll()) {
            histories.add(generate(stock.ticker(), first, last, random));
        }
        return histories;
    }

    /** Writes histories to {@code file} in the research R2 format. */
    public void write(Collection<PriceHistory> histories, Path file) {
        PriceHistoryJson.write(histories, file);
    }

    private PriceHistory generate(String ticker, LocalDate first, LocalDate last, Random random) {
        List<DailyClose> closes = new ArrayList<>();
        BigDecimal close = drawHundredths(settings.startingPrice(), random);
        closes.add(new DailyClose(first, close));
        for (LocalDate date = first.plusDays(1); !date.isAfter(last); date = date.plusDays(1)) {
            BigDecimal variation = drawHundredths(settings.dailyVariationPercent(), random);
            BigDecimal varied = Amounts.truncate(Amounts.divide(close.multiply(HUNDRED.add(variation)), HUNDRED));
            close = varied.max(settings.minClose());
            closes.add(new DailyClose(date, close));
        }
        return new PriceHistory(ticker, closes);
    }

    /** A value uniform in hundredths within {@code [min, max]}; the limits have at most 2 decimals. */
    private static BigDecimal drawHundredths(DecimalRange range, Random random) {
        long min = range.min().movePointRight(2).longValueExact();
        long max = range.max().movePointRight(2).longValueExact();
        return BigDecimal.valueOf(random.nextLong(min, max + 1), 2);
    }
}
