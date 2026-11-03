package com.soliscode.quant.market.quote;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.Symbol;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.curve.ZeroRateCurve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@DisplayName("Test for Quote")
public class QouteTest {

    private static final Symbol<RatePath> BENCHMARK_SYMBOL = Symbol.of("Benchmark Rate", RatePath.class);
    private static final Symbol<ZeroRateCurve> DISCOUNT_CURVE_SYMBOL = Symbol.of("Discount Curve", ZeroRateCurve.class);
    private static final Symbol<FactorPath<Double>> VOLATILITY_SYMBOL = Symbol.ofGenericType("Volatility",
            FactorPath.class);

    @Test
    @DisplayName("test that ofPrice creates a PriceQuote")
    public void testOfPrice() {
        Quote quote = Quote.ofPrice(95.0);
        assertEquals(95.0, quote.getValue());
        assertEquals(Markets.DEFAULT_MARKET, quote.getMarket());
        assertInstanceOf(PriceQuote.class, quote);
    }

    @Test
    @DisplayName("test that ofPrice with a date creates a PriceQuote")
    public void testOfPriceWithDate() {
        LocalDate date = LocalDate.of(2021, 10, 3);
        Quote quote = Quote.ofPrice(95.0, date);
        assertEquals(95.0, quote.getValue());
        assertEquals(date, quote.getTradeDate());
        assertEquals(Markets.DEFAULT_MARKET, quote.getMarket());
        assertInstanceOf(PriceQuote.class, quote);
    }

    @Test
    @DisplayName("test that ofPrice with a date creates a PriceQuote")
    public void testOfPriceWithDateAndMarket() {
        LocalDate date = LocalDate.of(2021, 10, 3);
        Quote quote = Quote.ofPrice(95.0, date, Markets.US_TREASURY_BOND_MARKET);
        assertInstanceOf(PriceQuote.class, quote);
        assertThat(quote.getValue()).isEqualTo(95.0);
        assertThat(quote.getTradeDate()).isEqualTo(date);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_TREASURY_BOND_MARKET);
    }

    @Test
    @DisplayName("test that ofPriceLike creates a price quote from other types of quotes")
    public void testOfPriceLike() {
        LocalDate date = LocalDate.of(2021, 10, 3);
        final PriceQuote expected = new PriceQuote(98.5, date, Markets.US_TREASURY_BOND_MARKET);

        YieldQuote yieldQuote = Quote.ofYield(0.05, date, Markets.US_TREASURY_BOND_MARKET);
        PriceQuote likeYieldQuote = Quote.ofPriceLike(yieldQuote, 98.5);
        assertThat(likeYieldQuote).isEqualTo(expected);

        SpreadQuote spreadQuote = Quote.ofSpread(0.05, BENCHMARK_SYMBOL, date, Markets.US_TREASURY_BOND_MARKET);
        PriceQuote likSpreadQuote = Quote.ofPriceLike(spreadQuote, 98.5);
        assertThat(likSpreadQuote).isEqualTo(expected);

        ZSpreadQuote zSpreadQuote = new ZSpreadQuote(0.05, DISCOUNT_CURVE_SYMBOL, date,
                Markets.US_TREASURY_BOND_MARKET);
        PriceQuote likeZSpreadQuote = Quote.ofPriceLike(zSpreadQuote, 98.5);
        assertThat(likeZSpreadQuote).isEqualTo(expected);

        OASQuote oasQuote = new OASQuote(0.05, DISCOUNT_CURVE_SYMBOL, VOLATILITY_SYMBOL, date,
                Markets.US_TREASURY_BOND_MARKET);
        PriceQuote likeOASQuote = Quote.ofPriceLike(oasQuote, 98.5);
        assertThat(likeOASQuote).isEqualTo(expected);
    }

    @Test
    @DisplayName("test that ofYield creates a YieldQuote")
    public void testOfYield() {
        Quote quote = Quote.ofYield(3.65);
        assertEquals(3.65, quote.getValue());
        assertEquals(Markets.DEFAULT_MARKET, quote.getMarket());
        assertInstanceOf(YieldQuote.class, quote);
    }

    @Test
    @DisplayName("test that ofYield with date creates a YieldQuote")
    public void testOfYieldWithDate() {
        LocalDate date = LocalDate.of(2021, 10, 3);
        Quote quote = Quote.ofYield(3.65, date);
        assertEquals(3.65, quote.getValue());
        assertEquals(date, quote.getTradeDate());
        assertEquals(Markets.DEFAULT_MARKET, quote.getMarket());
        assertInstanceOf(YieldQuote.class, quote);
    }

    @Test
    @DisplayName("test that ofYield with date and market creates a YieldQuote")
    public void testOfYieldWithDateAndMarket() {
        LocalDate date = LocalDate.of(2021, 10, 3);
        Quote quote = Quote.ofYield(3.65, date, Markets.US_TREASURY_BOND_MARKET);
        assertEquals(3.65, quote.getValue());
        assertEquals(date, quote.getTradeDate());
        assertEquals(Markets.US_TREASURY_BOND_MARKET, quote.getMarket());
        assertInstanceOf(YieldQuote.class, quote);
    }

    @Test
    @DisplayName("test that ofYieldLike creates a yield quote from other types of quotes")
    public void testOfYieldLike() {
        LocalDate date = LocalDate.of(2021, 10, 3);
        final YieldQuote expected = new YieldQuote(0.05, date, Markets.US_TREASURY_BOND_MARKET);

        PriceQuote priceQuote = new PriceQuote(98.5, date, Markets.US_TREASURY_BOND_MARKET);
        YieldQuote likePriceQuote = Quote.ofYieldLike(priceQuote, 0.05);
        assertThat(likePriceQuote).isEqualTo(expected);

        SpreadQuote spreadQuote = new SpreadQuote(0.05, BENCHMARK_SYMBOL, date, Markets.US_TREASURY_BOND_MARKET);
        YieldQuote likSpreadQuote = Quote.ofYieldLike(spreadQuote, 0.05);
        assertThat(likSpreadQuote).isEqualTo(expected);

        ZSpreadQuote zSpreadQuote = new ZSpreadQuote(0.05, DISCOUNT_CURVE_SYMBOL, date,
                Markets.US_TREASURY_BOND_MARKET);
        YieldQuote likeZSpreadQuote = Quote.ofYieldLike(zSpreadQuote, 0.05);
        assertThat(likeZSpreadQuote).isEqualTo(expected);

        OASQuote oasQuote = new OASQuote(0.05, DISCOUNT_CURVE_SYMBOL, VOLATILITY_SYMBOL, date,
                Markets.US_TREASURY_BOND_MARKET);
        YieldQuote likeOASQuote = Quote.ofYieldLike(oasQuote, 0.05);
        assertThat(likeOASQuote).isEqualTo(expected);
    }

    @Test
    @DisplayName("test that ofSpread creates a SpreadQuote")
    public void testOfSpread() {
        Symbol<RatePath> benchmarkRateKey = Symbol.of("Benchmark Rate", RatePath.class);

        Quote quote = Quote.ofSpread(0.02, benchmarkRateKey);
        assertEquals(0.02, quote.getValue());
        assertEquals(Markets.DEFAULT_MARKET, quote.getMarket());
        assertInstanceOf(SpreadQuote.class, quote);

        SpreadQuote spreadQuote = (SpreadQuote) quote;
        assertEquals(benchmarkRateKey, spreadQuote.getBenchmarkRateSymbol());
    }

    @Test
    @DisplayName("test that ofSpread with date creates a SpreadQuote")
    public void testOfSpreadWithDate() {
        Symbol<RatePath> benchmarkRateKey = Symbol.of("Benchmark Rate", RatePath.class);
        LocalDate date = LocalDate.of(2021, 10, 3);

        Quote quote = Quote.ofSpread(0.02, benchmarkRateKey, date);
        assertEquals(0.02, quote.getValue());
        assertEquals(date, quote.getTradeDate());
        assertEquals(Markets.DEFAULT_MARKET, quote.getMarket());
        assertInstanceOf(SpreadQuote.class, quote);

        SpreadQuote spreadQuote = (SpreadQuote) quote;
        assertEquals(benchmarkRateKey, spreadQuote.getBenchmarkRateSymbol());
    }

    @Test
    @DisplayName("test that ofSpread with date and market creates a SpreadQuote")
    public void testOfSpreadWithDateAndMarket() {
        Symbol<RatePath> benchmarkRateKey = Symbol.of("Benchmark Rate", RatePath.class);
        LocalDate date = LocalDate.of(2021, 10, 3);

        Quote quote = Quote.ofSpread(0.02, benchmarkRateKey, date, Markets.US_TREASURY_BOND_MARKET);
        assertEquals(0.02, quote.getValue());
        assertEquals(date, quote.getTradeDate());
        assertEquals(Markets.US_TREASURY_BOND_MARKET, quote.getMarket());
        assertInstanceOf(SpreadQuote.class, quote);

        SpreadQuote spreadQuote = (SpreadQuote) quote;
        assertEquals(benchmarkRateKey, spreadQuote.getBenchmarkRateSymbol());
    }
}
