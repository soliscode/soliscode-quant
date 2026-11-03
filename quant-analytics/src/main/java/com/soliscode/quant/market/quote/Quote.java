package com.soliscode.quant.market.quote;

import java.time.LocalDate;
import java.time.ZoneId;

import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.Symbol;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/**
 * Interface for a  market quote for an instrument.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Quote {
    /**
     * Gets the value for the quote. The meaning of the value depends on the
     * type of the quote (i.e. price, yield, spread, etc.).
     *
     * @return the value.
     */
    double getValue();

    /**
     * Get the market for the quote.
     *
     * @return the market
     */
    Market getMarket();

    /**
     * Gets the date that the instrument would trade.
     *
     * @return the date.
     */
    LocalDate getTradeDate();

    /**
     * Gets the date that the instrument would settle.
     *
     * @return the date.
     */
    LocalDate getSettleDate();

    /**
     * Creates a copy of the quote, replacing the trade date. The settlement date will be calculated based upon the
     * default settle delay for the market.
     *
     * @param tradeDate The trade date for the new quote.
     * @return A new instance of the quote.
     */
    Quote withTradeDate(LocalDate tradeDate);

    /**
     * Create a market quote based up a price. The date will be equal to {@link LocalDate#now()} and the market
     * will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param price the price for the quote.
     * @return A quote with the specified price.
     */
    static PriceQuote ofPrice(final double price) {
        return new PriceQuote(price, LocalDate.now(ZoneId.systemDefault()), Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a price and a date. The market will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param price The price for the quote.
     * @param tradeDate  The date of the quote.
     * @return A quote with the specified price and date.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    static PriceQuote ofPrice(final double price, final LocalDate tradeDate) {
        return new PriceQuote(price, tradeDate, Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a price and a date. The market will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param price The price for the quote.
     * @param tradeDate  The date of the quote.
     * @param market The market the instrument would trade on.
     * @return A quote with the specified price and date.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    static PriceQuote ofPrice(final double price, final LocalDate tradeDate, final Market market) {
        return new PriceQuote(price, tradeDate, market);
    }

    /**
     * Create a market quote based upon a price with the same dates and market as another quote.
     * @param quote The quote to get the dates and market from.
     * @param price The price to the quote.
     * @return a price quote.
     */
    static PriceQuote ofPriceLike(final Quote quote, final double price) {
        return new PriceQuote(price, quote.getTradeDate(), quote.getSettleDate(), quote.getMarket());
    }

    /**
     * Create a market quote based up a yield. The date will be equal to {@link LocalDate#now()} and the market
     * will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param yield the yield for the quote.
     * @return A quote with the specified yield.
     */
    static YieldQuote ofYield(final double yield) {
        return new YieldQuote(yield, LocalDate.now(ZoneId.systemDefault()), Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a yield and a date. The market will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param yield the yield for the quote.
     * @param tradeDate  The date of the quote.
     * @return A quote with the specified yield and date.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    static YieldQuote ofYield(final double yield, final LocalDate tradeDate) {
        return new YieldQuote(yield, tradeDate, Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a yield and a date for a market.
     *
     * @param yield   The yield for the quote.
     * @param tradeDate    The date of the quote.
     * @param market  The market for the quote.
     * @throws NullPointerException if the {@code date} or {@code market} argument is null.
     * @return A quote with the specified yield and date.
     */
    static YieldQuote ofYield(final double yield, final LocalDate tradeDate, final Market market) {
        return new YieldQuote(yield, tradeDate, market);
    }

    /**
     * Create a market quote based upon a yield with the same dates and market as another quote.
     * @param quote The quote to get the dates and market from.
     * @param yield The yield to the quote.
     * @return a price quote.
     */
    static YieldQuote ofYieldLike(final Quote quote, final double yield) {
        return new YieldQuote(yield, quote.getTradeDate(), quote.getSettleDate(), quote.getMarket());
    }

    /**
     * Create a market quote based up a spread to a benchmark rate. The date will be equal to {@link LocalDate#now()}
     * and the market will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param spread               The spread for the quote.
     * @param benchmarkRateSymbol  The symbol for the benchmark rate.
     * @return A quote with the specified spread and benchmark.
     * @throws NullPointerException if the {@code benchmarkRateKey} argument is null.
     */
    static Quote ofSpread(final double spread, final Symbol<RatePath> benchmarkRateSymbol) {
        return new SpreadQuote(spread, benchmarkRateSymbol,
                LocalDate.now(ZoneId.systemDefault()), Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a spread to a benchmark rate and a date. The market will be the
     * {@link Markets#DEFAULT_MARKET}.
     *
     * @param spread              The spread for the quote.
     * @param benchmarkRateSymbol The key for the benchmark rate.
     * @param tradeDate           The date of the quote.
     * @return A quote with the specified spread and date.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    static Quote ofSpread(final double spread, final Symbol<RatePath> benchmarkRateSymbol, final LocalDate tradeDate) {
        return new SpreadQuote(spread, benchmarkRateSymbol, tradeDate, Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a spread to a benchmark rate and a date for a market.
     *
     * @param spread              The spread for the quote.
     * @param benchmarkRateSymbol The key for the benchmark rate.
     * @param tradeDate           The date of the quote.
     * @param market              The market for the quote.
     * @throws NullPointerException if the {@code date} or {@code market} argument is null.
     * @return A quote with the specified yield and date.
     */
    static SpreadQuote ofSpread(final double spread, final Symbol<RatePath> benchmarkRateSymbol,
            final LocalDate tradeDate, final Market market) {
        return new SpreadQuote(spread, benchmarkRateSymbol, tradeDate, market);
    }

    /**
     * Create a market quote based up a z-spread to a discount rate curve. The date will be equal to
     * {@link LocalDate#now()} and the market will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param spread               The spread for the quote.
     * @param discountCurveSymbol  The symbol for the benchmark rate.
     * @return A quote with the specified spread and benchmark.
     * @throws NullPointerException if the {@code discountCurveSymbol} argument is null.
     */
    static ZSpreadQuote ofZSpread(final double spread, final Symbol<ZeroRateCurve> discountCurveSymbol) {
        return new ZSpreadQuote(spread, discountCurveSymbol,
                LocalDate.now(ZoneId.systemDefault()), Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a spread to a benchmark rate and a date. The market will be the
     * {@link Markets#DEFAULT_MARKET}.
     *
     * @param spread              The spread for the quote.
     * @param discountCurveSymbol The key for the benchmark rate.
     * @param tradeDate           The date of the quote.
     * @return A quote with the specified spread and date.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    static ZSpreadQuote ofZSpread(final double spread, final Symbol<ZeroRateCurve> discountCurveSymbol,
            final LocalDate tradeDate) {
        return new ZSpreadQuote(spread, discountCurveSymbol, tradeDate, Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a spread to a benchmark rate and a date for a market.
     *
     * @param spread              The spread for the quote.
     * @param tradeDate           The date of the quote.
     * @param market              The market for the quote.
     * @throws NullPointerException if the {@code date} or {@code market} argument is null.
     * @return A quote with the specified yield and date.
     */
    static ZSpreadQuote ofZSpread(final double spread, final LocalDate tradeDate, final Market market) {
        return new ZSpreadQuote(spread, market.getDiscountCurveSymbol(), tradeDate, market);
    }

    /**
     * Create a market quote based up a spread to a benchmark rate and a date for a market.
     *
     * @param spread              The spread for the quote.
     * @param tradeDate           The date the instrument would trade.
     * @param settleDate           The date the instrument would settle.
     * @param market              The market for the quote.
     * @throws NullPointerException if the {@code date} or {@code market} argument is null.
     * @return A quote with the specified yield and date.
     */
    static ZSpreadQuote ofZSpread(final double spread, final LocalDate tradeDate, final LocalDate settleDate,
            final Market market) {
        return new ZSpreadQuote(spread, market.getDiscountCurveSymbol(), tradeDate, settleDate, market);
    }

    /**
     * Create a market quote based up a oas to a discount rate curve. The date will be equal to
     * {@link LocalDate#now()} and the market will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param oas  The oas for the quote.
     * @return A quote with the specified oas and discount curve.
     * @throws NullPointerException if the {@code discountCurveSymbol} argument is null.
     */
    static OASQuote ofOAS(final double oas) {
        return ofOAS(oas, LocalDate.now(ZoneId.systemDefault()), Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a oas to a discount rate curve. The date will be equal to
     * {@link LocalDate#now()} and the market will be the {@link Markets#DEFAULT_MARKET}.
     *
     * @param oas  The oas for the quote.
     * @param tradeDate The date of the quote.
     * @return A quote with the specified oas and discount curve.
     * @throws NullPointerException if the {@code discountCurveSymbol} argument is null.
     */
    static OASQuote ofOAS(final double oas, final LocalDate tradeDate) {
        return ofOAS(oas, tradeDate, Markets.DEFAULT_MARKET);
    }

    /**
     * Create a market quote based up a spread to a benchmark rate and a date for a market.
     *
     * @param spread              The spread for the quote.
     * @param tradeDate           The date of the quote.
     * @param market              The market for the quote.
     * @throws NullPointerException if the {@code date} or {@code market} argument is null.
     * @return A quote with the specified yield and date.
     */
    static OASQuote ofOAS(final double spread, final LocalDate tradeDate, final Market market) {
        return new OASQuote(spread, market.getDiscountCurveSymbol(), market.getVolatilitySymbol(), tradeDate, market);
    }
}
