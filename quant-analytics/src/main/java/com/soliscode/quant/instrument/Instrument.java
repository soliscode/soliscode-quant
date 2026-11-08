package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.QuoteTypeNotSupported;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;

/**
 * This is the common interface for all financial instruments.
 *
 * @param <M> the type of market the instrument is traded on.
 * @author evanbergstrom
 * @since 1.0.0‚
 */
public interface Instrument<M extends Market> {

    /**
     * The market that the instrument is traded in. The {@code Market} object contains the
     * standards for the market (i.e. business days, settlement date delay, yield conventions,
     * etc.)
     * @return The market for the instrument
     */
    M getMarket();

    /**
     * The holiday calendar that determines the days on which the instrument can either trade
     * or settle.
     * @return The holiday calendar for the instrument.
     */
    Calendar getCalendar();

    /**
     * Determines the settlement date for the bond based upon the date the bond was traded. The
     * settlement date normally be delayed one or more business days from the trade date. The
     * number of days of delay is available using {@link Market#getDefaultSettleDelay()}.
     *
     * @param tradeDate The date the bond is traded
     * @return The date the bond will settle after being traded on the supplied trade date.
     */
    LocalDate settleDate(LocalDate tradeDate);

    /**
     * Calculates the present value of the instrument from market scenario.
     *
     * @param tradeDate  The date the instrument is traded.
     * @param scenario   The market scenario for the instrument.
     * @return The present value of the instrument.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     * @throws QuoteTypeNotSupported if the quote is not a supported type (i.e. {@link PriceQuote},
     *                               {@link YieldQuote}, {@link SpreadQuote}).
     */
    double presentValue(LocalDate tradeDate, Scenario scenario);

    /**
     * Calculates the present value of the instrument from a market quote and a market scenario.
     *
     * @param quote       The quote for the instrument in the market.
     * @param scenario    The market scenario for the instrument.
     * @return The present value of the instrument.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     * @throws QuoteTypeNotSupported if the quote is not a supported type (i.e. {@link PriceQuote},
     *                               {@link YieldQuote}, {@link SpreadQuote}).
     */
    double presentValueFromQuote(Quote quote, Scenario scenario);

    /**
     * Common interface for all instrument builders.
     *
     * @param <B>  The builder class.
     * @param <M>  The market class.
     * @param <I>  The instrument class.
     */
    interface Builder<B extends Builder<B, M, I>, M extends Market, I extends Instrument<M>>
            extends com.soliscode.common.core.builder.Builder<B, I> {

        /**
         * Sets the market the instrument trades on. The market will be used to determine default values for
         * various fields on the instrument. Possible values for the market can be found in
         * {@link Markets}.
         *
         * @param market The market the bonds trades on.
         * @return An instance of the builder object.
         * @throws NullPointerException if the {@code market} argument is null.
         */
        B setMarket(M market);

        /**
         * Returns the market the bond trades in if it has been set in the builder.
         * @return an {@code Optional} containing the market if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        Optional<M> getMarket();

        /**
         * Sets the holiday calendar used to determine business days for the market the instrument trades on.
         * Possible values for the holiday calendar can be fond in {@link Calendars HolidayCalendars}.
         *
         * @param calendar The holiday calendar used to determine business days.
         * @return An instance of the builder object.
         * @throws NullPointerException if the {@code calendar} argument is null.
         */
        B setHolidayCalendar(Calendar calendar);

        /**
         * Returns the holiday calendar if it has been set.
         * @return an {@code Optional} containing the holiday calendar if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
        */
        Optional<Calendar> getHolidayCalendar();
    }
}
