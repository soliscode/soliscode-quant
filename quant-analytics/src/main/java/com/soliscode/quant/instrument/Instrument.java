/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quotable;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Priceable;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.catalog.Calendars;

/**
 * This is the common interface for all financial instruments.
 *
 * @param <M> the type of market the instrument is traded on.
 * @author evanbergstrom
 * @since 1.0.0‚
 */
public interface Instrument<M extends Market> extends Quotable, Priceable {

    /**
     * The market that the instrument is traded in. The {@code Market} object contains the
     * standards for the market (i.e. business days, settlement date delay, yield conventions,
     * etc.)
     * @return The market for the instrument
     */
    @Override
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
     * number of days of delay is available using {@link Market#getSettleDelay(LocalDate)}.
     *
     * @param tradeDate The date the bond is traded
     * @return The date the bond will settle after being traded on the supplied trade date.
     */
    LocalDate settleDate(LocalDate tradeDate);

    /**
     * Returns the instrument's cash flows in money, from its start, in the order they are paid. Each is for the
     * notional outstanding before it, and none allows for an option's exercise. A cash flow that is not principal is
     * given as interest. What an index adds to principal is one of its own, {@link CashflowKind#INDEX_UPLIFT}, after
     * the cash flow it is paid with, where it is not 0.
     *
     * @param scenario The market scenario: the rate paths that the coupons need, if any do.
     * @return the cash flows, unmodifiable.
     * @throws NullPointerException if {@code scenario} is {@code null}.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    default List<InstrumentCashflow> cashflows(final Scenario scenario) {
        Objects.requireNonNull(scenario, "scenario");
        final CashflowSchedule schedule = getPricingTerms().getCashflows();
        final List<List<InstrumentCashflow>> flows = new ArrayList<>(Collections.nCopies(schedule.size(), List.of()));
        final int[] asScheduled = IntStream.range(0, flows.size()).boxed()
                .sorted(Comparator.comparing((Integer i) -> schedule.get(i).getScheduledDate())
                        .thenComparing(i -> schedule.get(i).isPrincipal())).mapToInt(Integer::intValue).toArray();
        double notional = schedule.getOriginalNotional();
        for (final int i : asScheduled) {
            final Cashflow cashflow = schedule.get(i);
            final double uplift = cashflow.getIndexUplift(scenario, notional);
            final InstrumentCashflow flow = new InstrumentCashflow(cashflow.getDate(), cashflow.getScheduledDate(),
                    cashflow.getCashAmount(scenario, notional) - uplift, getCurrency(),
                    cashflow.isPrincipal() ? CashflowKind.PRINCIPAL : CashflowKind.INTEREST, 0,
                    cashflow.isCertainBeforeUplift());
            flows.set(i, uplift == 0.0 ? List.of(flow) : List.of(flow, new InstrumentCashflow(flow.paymentDate(),
                    flow.scheduledDate(), uplift, flow.currency(), CashflowKind.INDEX_UPLIFT, 0,
                    cashflow.isCertain())));
            notional -= cashflow.getNotionalAmount(scenario, notional);
        }
        return flows.stream().flatMap(List::stream).toList();
    }

    /**
     * Analyzes the instrument from a market quote: the measures asked for, each with its value or a typed error, by
     * the pricing engine under the context its market gives
     * ({@link PricingContext#forInstrument(Priceable, Scenario)}): the default model
     * ({@link com.soliscode.quant.pricing.LatticeModel#bdt()}), its market's option convention and its market
     * convention's yield solver settings. To price under another model, option convention or solver, call
     * {@link PricingEngine#analyze} with a context that sets it.
     *
     * @param quote    The quote for the instrument in the market.
     * @param measures The measures to compute.
     * @param scenario The market scenario: the curves, volatility and rate paths the measures need.
     * @return the analysis.
     * @throws NullPointerException if an argument, or a measure in the set, is {@code null}.
     * @throws IllegalArgumentException if the set of measures is empty.
     */
    default Analysis analyze(final Quote quote, final Set<? extends Measure<?>> measures, final Scenario scenario) {
        return PricingEngine.of(PricingContext.forInstrument(this, scenario)).analyze(this, quote, measures);
    }

    /**
     * Calculates the present value of the instrument from market scenario.
     *
     * @param tradeDate  The date the instrument is traded.
     * @param scenario   The market scenario for the instrument.
     * @return The present value of the instrument.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
     */
    double presentValue(LocalDate tradeDate, Scenario scenario);

    /**
     * Calculates the present value of the instrument from a market quote and a market scenario.
     *
     * @param quote       The quote for the instrument in the market.
     * @param scenario    The market scenario for the instrument.
     * @return The present value of the instrument.
     * @throws MissingFactorException if a required market factor is missing from the scenario.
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
