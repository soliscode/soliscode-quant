/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingTerms;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.terms.CashflowGenerator;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.CouponTerms;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.IndexedRate;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.LegCashflows;
import com.soliscode.quant.terms.NotionalOnly;
import com.soliscode.quant.terms.RateObservation;
import com.soliscode.quant.terms.ScheduleTerms;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.terms.SwapTerms;
import com.soliscode.quant.terms.catalog.SwapType;
import com.soliscode.quant.terms.catalog.TermsSetting;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;

/// An interest-rate swap: legs in one currency, some received and some paid (F-002 requirements R-39 and R-55).
///
/// ```java
/// Swap swap = Swap.builder(SwapTypes.GBP_SONIA_OIS)
///         .setStartDate(start).setMaturityDate(maturity)
///         .setFixedSide(Side.PAY).setFixedRate(0.0375).setNotional(10_000_000)
///         .build();
/// double value = swap.presentValue(tradeDate, scenario);
/// double parRate = swap.parRate(tradeDate, scenario);
/// ```
///
/// Its value is that of the payments still to be made, each on its leg's sign, on the discount curve of its market.
/// The floating payments are projected from the index's own path in the scenario, which may be on another curve. The
/// value is positive where the holder is owed more than they owe.
///
/// - **It is valued on the trade date** where its market is a [com.soliscode.quant.market.SwapMarket], so that a
///   payment counts until it is made. A swap that has not started is valued on that date too.
/// - **The measures it has** are the present value and the price, which are one, the accrued interest, for information,
///   [Measures#PAR_RATE], the effective measures and key rates, and the vega under a model with a volatility. No yield
///   or spread measures it, and it has no life ([PricingTerms#isSpreadMeasured()],
///   [PricingTerms#isNotionalRepaid()]).
///
/// A swap is immutable.
public final class Swap extends AbstractInstrument<Market> {

    private final SwapTerms terms;
    private final List<LegCashflows> cashflows;
    private final PricingTerms pricingTerms;
    private final @Nullable Builder settings;

    private Swap(final SwapTerms termsArg, final @Nullable Builder settingsArg) {
        super(termsArg.market(), termsArg.settlementCalendar());
        this.terms = termsArg;
        this.cashflows = generate(termsArg.legs());
        this.pricingTerms = pricingTerms(termsArg.legs(), cashflows);
        this.settings = settingsArg;
    }

    private static List<LegCashflows> generate(final List<Leg> legs) {
        return legs.stream().map(CashflowGenerator::generate).toList();
    }

    private static PricingTerms pricingTerms(final List<Leg> legs, final List<LegCashflows> cashflows) {
        final PricingTerms.Builder builder = PricingTerms.builder(signed(legs, cashflows), MarketConvention.DEFAULT,
                PriceConvention.DIRTY_PRICE)
                .setSpreadMeasured(false)
                .setNotionalRepaid(false)
                .setAccruedInterest((date, scenario) -> accruedInterest(legs, cashflows, date, scenario));
        SwapParRate.of(legs, cashflows).ifPresent(leg -> builder.setParRate(rate -> {
            final List<Leg> changed = leg.at(rate);
            return signed(changed, generate(changed));
        }, leg.linear()));
        return builder.build();
    }

    /// The legs' cash flows as one schedule, each with its leg's sign.
    private static CashflowSchedule signed(final List<Leg> legs, final List<LegCashflows> cashflows) {
        final List<Cashflow> signed = new ArrayList<>();
        for (int i = 0; i < legs.size(); i++) {
            final CashflowSchedule schedule = cashflows.get(i).schedule();
            // A leg's repayments are certain, so they need no scenario.
            final double[] outstanding = Outstanding.before(schedule, Scenario.empty());
            for (int j = 0; j < outstanding.length; j++) {
                signed.add(new SignedCashflow(schedule.get(j), outstanding[j], sign(legs.get(i))));
            }
        }
        return CashflowSchedule.of(signed, Math.abs(legs.getFirst().notional()));
    }

    private static double accruedInterest(final List<Leg> legs, final List<LegCashflows> cashflows,
            final LocalDate date, final Scenario scenario) {
        double accrued = 0.0;
        for (int i = 0; i < legs.size(); i++) {
            accrued += sign(legs.get(i)) * cashflows.get(i).accruedInterest(date, scenario);
        }
        return accrued;
    }

    private static double sign(final Leg leg) {
        return leg.side() == Side.RECEIVE ? 1.0 : -1.0;
    }

    /// Returns the swap of terms made another way than by a builder.
    ///
    /// @param terms the terms.
    /// @return the swap.
    /// @throws NullPointerException if `terms` is `null`.
    public static Swap of(final SwapTerms terms) {
        return new Swap(Objects.requireNonNull(terms, "terms"), null);
    }

    /// Returns a builder with no conventions, which takes a market and the legs whole.
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder((SwapType) null);
    }

    /// Returns a builder that holds the conventions of a type of swap. The caller gives the dates, the side and the
    /// rate of the fixed leg, and whatever the type has no source for ([SwapType#getUnsourced()]).
    ///
    /// @param type the type.
    /// @return a new builder.
    /// @throws NullPointerException if `type` is `null`.
    public static Builder builder(final SwapType type) {
        return new Builder(Objects.requireNonNull(type, "type"));
    }

    /// Returns a builder that holds this swap's settings. That of a swap made by [#of(SwapTerms)] holds its market, its
    /// calendar and its legs whole.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return settings != null ? settings.copy() : new Builder(terms);
    }

    /// Calculates the value of the swap on the curves of a scenario: what the holder is owed less what they owe.
    ///
    /// @param tradeDate the date of the valuation.
    /// @param scenario  the market scenario: the market's discount curve, and the path of each leg's index.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot value it; its cause is the original
    ///         exception (a [com.soliscode.quant.model.MissingFactorException] for a missing curve or fixing, say).
    @Override
    public double presentValue(final LocalDate tradeDate, final Scenario scenario) {
        return measure(Measures.PRESENT_VALUE, tradeDate, scenario);
    }

    /// Calculates the par rate of the swap ([Measures#PAR_RATE]): the rate of the fixed leg at which the swap is worth
    /// nothing. Of two floating legs, it is the spread of the first. It is of the first leg of the terms whose interest
    /// is certain and has a rate, or else of the first that has one.
    ///
    /// @param tradeDate the date of the valuation.
    /// @param scenario  the market scenario: the market's discount curve, and the path of each leg's index.
    /// @return the rate, as a decimal: 0.05 is 5%.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot find it; its cause is the original
    ///         exception.
    public double parRate(final LocalDate tradeDate, final Scenario scenario) {
        return measure(Measures.PAR_RATE, tradeDate, scenario);
    }

    /// A measure of the value on the curves, which is that at a spread of 0.
    private double measure(final Measure<Double> measure, final LocalDate tradeDate, final Scenario scenario) {
        final OASQuote quote = new OASQuote(0.0, getMarket().getDiscountCurveSymbol(),
                getMarket().getVolatilitySymbol(), tradeDate, settleDate(tradeDate), getMarket());
        return analyze(quote, Set.of(measure), scenario).getDouble(measure);
    }

    /// Calculates the present value of the swap from a market quote ([Measures#PRESENT_VALUE]): of a price, the price,
    /// and of a spread of 0, the value on the curves. A yield or another spread gives none.
    ///
    /// @param quote    the quote.
    /// @param scenario the market scenario.
    /// @return the present value.
    /// @throws com.soliscode.quant.pricing.MeasureException if the engine cannot value it; its cause is the original
    ///         exception.
    @Override
    public double presentValueFromQuote(final Quote quote, final Scenario scenario) {
        return analyze(quote, Set.of(Measures.PRESENT_VALUE), scenario).getDouble(Measures.PRESENT_VALUE);
    }

    /// Returns each leg's cash flows in money, from its start, in the order they are paid and then of the legs. An
    /// amount is positive if the holder receives it. Each says the number of its leg in the terms, and is scheduled on
    /// the end of its period.
    ///
    /// @param scenario the market scenario: the path of each leg's index.
    /// @return the cash flows, unmodifiable.
    /// @throws NullPointerException if `scenario` is `null`.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario lacks a path or a fixing.
    @Override
    public List<InstrumentCashflow> cashflows(final Scenario scenario) {
        Objects.requireNonNull(scenario, "scenario");
        final List<InstrumentCashflow> flows = new ArrayList<>();
        for (int i = 0; i < cashflows.size(); i++) {
            flows.addAll(Outstanding.cashflows(cashflows.get(i).schedule(), scenario, getCurrency(), i,
                    sign(terms.legs().get(i))));
        }
        // The sort is stable, so the legs keep their order on a date.
        flows.sort(Comparator.comparing(InstrumentCashflow::paymentDate));
        return List.copyOf(flows);
    }

    /// Returns the date that a swap traded on a date is valued on: its market's settlement delay after it, on the
    /// swap's calendar. That of a [com.soliscode.quant.market.SwapMarket] is none, and the date is the trade's.
    ///
    /// @param tradeDate the trade date.
    /// @return the date.
    @Override
    public LocalDate settleDate(final LocalDate tradeDate) {
        return getCalendar().plusBusinessDays(tradeDate, getMarket().getSettleDelay(tradeDate));
    }

    /// Returns the currency of the legs, which is the market's.
    ///
    /// @return the currency.
    @Override
    public Currency getCurrency() {
        return terms.currency();
    }

    /// Returns the swap's terms.
    ///
    /// @return the terms.
    public SwapTerms getTerms() {
        return terms;
    }

    /// Returns the terms the engine prices the swap by: one schedule of cash flows with the legs' signs.
    ///
    /// @return the pricing terms.
    @Override
    public PricingTerms getPricingTerms() {
        return pricingTerms;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Builder
    // ----------------------------------------------------------------------------------------------------------------

    /// A builder of [Swap].
    ///
    /// - That of a type ([Swap#builder(SwapType)]) makes the two legs, the fixed one first, on a notional that is never
    ///   paid. It needs a start date, a maturity, and the fixed leg's side and rate, none of which has a default: a
    ///   side taken for granted would give a value of the wrong sign. Each of the type's conventions can be replaced.
    /// - That without one ([Swap#builder()]) takes a market and the legs whole ([#setLegs(List)]).
    public static final class Builder extends AbstractInstrument.Builder<Builder, Market, Swap> {

        private static final double DEFAULT_NOTIONAL = 100.0;

        private final @Nullable SwapType type;
        // The settings made, by their setters' names without `set`.
        private final Set<String> given = new HashSet<>();
        private List<Leg> legs = List.of();
        private @Nullable LocalDate startDate;
        private @Nullable LocalDate maturityDate;
        private @Nullable Side fixedSide;
        private @Nullable Double fixedRate;
        private double notional = DEFAULT_NOTIONAL;
        private double floatingSpread;
        private @Nullable DayCount fixedDayCount;
        private @Nullable DayCount floatingDayCount;
        private @Nullable Period fixedPeriod;
        private @Nullable Period floatingPeriod;
        private @Nullable DateAdjustment dateAdjustment;
        private @Nullable RollConvention rollConvention;
        private @Nullable Integer paymentLag;
        private @Nullable Boolean interestFollowsAdjustment;
        private @Nullable Symbol<RatePath> index;
        private @Nullable RateObservation observation;

        private Builder(final @Nullable SwapType typeArg) {
            this.type = typeArg;
            if (typeArg != null) {
                super.setMarket(typeArg.getMarket());
                given.clear();
            }
        }

        private Builder(final SwapTerms terms) {
            this.type = null;
            setMarket(terms.market());
            setHolidayCalendar(terms.settlementCalendar());
            setLegs(terms.legs());
        }

        private Builder(final Builder other) {
            super(other);
            this.type = other.type;
            this.given.addAll(other.given);
            this.legs = other.legs;
            this.startDate = other.startDate;
            this.maturityDate = other.maturityDate;
            this.fixedSide = other.fixedSide;
            this.fixedRate = other.fixedRate;
            this.notional = other.notional;
            this.floatingSpread = other.floatingSpread;
            this.fixedDayCount = other.fixedDayCount;
            this.floatingDayCount = other.floatingDayCount;
            this.fixedPeriod = other.fixedPeriod;
            this.floatingPeriod = other.floatingPeriod;
            this.dateAdjustment = other.dateAdjustment;
            this.rollConvention = other.rollConvention;
            this.paymentLag = other.paymentLag;
            this.interestFollowsAdjustment = other.interestFollowsAdjustment;
            this.index = other.index;
            this.observation = other.observation;
        }

        /// Sets the market, whose discount curve values the swap, and with it the calendar.
        ///
        /// @param market the market.
        /// @return this builder.
        /// @throws NullPointerException if `market` is `null`.
        @Override
        public Builder setMarket(final Market market) {
            super.setMarket(Objects.requireNonNull(market, "market"));
            // The calendar is the market's, until one is set after it.
            given.remove("holidayCalendar");
            given.add("market");
            return this;
        }

        /// Sets the calendar that the payments of a type's legs and the settlement move by. Legs given whole keep their
        /// own.
        ///
        /// @param calendar the calendar.
        /// @return this builder.
        /// @throws NullPointerException if `calendar` is `null`.
        @Override
        public Builder setHolidayCalendar(final Calendar calendar) {
            super.setHolidayCalendar(Objects.requireNonNull(calendar, "holidayCalendar"));
            given.add("holidayCalendar");
            return this;
        }

        /// Sets the legs whole, in place of any there are. No setting that the legs are made of can be given beside
        /// them.
        ///
        /// @param legsArg the legs.
        /// @return this builder.
        /// @throws NullPointerException if `legsArg` or a leg is `null`.
        public Builder setLegs(final List<Leg> legsArg) {
            this.legs = List.copyOf(Objects.requireNonNull(legsArg, "legs"));
            return this;
        }

        /// Sets the legs whole, as [#setLegs(List)] does.
        ///
        /// @param legsArg the legs.
        /// @return this builder.
        /// @throws NullPointerException if a leg is `null`.
        public Builder setLegs(final Leg... legsArg) {
            return setLegs(List.of(legsArg));
        }

        /// Sets the date interest accrues from. A new swap usually starts on its market's spot date
        /// ([com.soliscode.quant.market.SwapMarket#getSpotDate(LocalDate)]).
        ///
        /// @param startDateArg the date.
        /// @return this builder.
        public Builder setStartDate(final LocalDate startDateArg) {
            this.startDate = Objects.requireNonNull(startDateArg, "startDate");
            return made("startDate");
        }

        /// Sets the date the swap ends on.
        ///
        /// @param maturityDateArg the date, before any adjustment.
        /// @return this builder.
        public Builder setMaturityDate(final LocalDate maturityDateArg) {
            this.maturityDate = Objects.requireNonNull(maturityDateArg, "maturityDate");
            return made("maturityDate");
        }

        /// Sets whether the holder pays the fixed rate or receives it. The floating leg has the other side.
        ///
        /// @param fixedSideArg the side of the fixed leg.
        /// @return this builder.
        public Builder setFixedSide(final Side fixedSideArg) {
            this.fixedSide = Objects.requireNonNull(fixedSideArg, "fixedSide");
            return made("fixedSide");
        }

        /// Sets the fixed rate.
        ///
        /// @param fixedRateArg the annual rate, as a decimal: 0.05 is 5%.
        /// @return this builder.
        public Builder setFixedRate(final double fixedRateArg) {
            this.fixedRate = fixedRateArg;
            return made("fixedRate");
        }

        /// Sets the notional of both legs; 100 by default.
        ///
        /// @param notionalArg the notional.
        /// @return this builder.
        public Builder setNotional(final double notionalArg) {
            this.notional = notionalArg;
            return made("notional");
        }

        /// Sets the spread over the index; 0 by default.
        ///
        /// @param floatingSpreadArg the spread, as a decimal: 0.001 is 10 basis points.
        /// @return this builder.
        public Builder setFloatingSpread(final double floatingSpreadArg) {
            this.floatingSpread = floatingSpreadArg;
            return made("floatingSpread");
        }

        /// Sets the day count of the fixed leg, in place of the type's.
        ///
        /// @param dayCount the day count.
        /// @return this builder.
        public Builder setFixedDayCount(final DayCount dayCount) {
            this.fixedDayCount = Objects.requireNonNull(dayCount, "fixedDayCount");
            return made("fixedDayCount");
        }

        /// Sets the day count of the floating leg, in place of the type's.
        ///
        /// @param dayCount the day count.
        /// @return this builder.
        public Builder setFloatingDayCount(final DayCount dayCount) {
            this.floatingDayCount = Objects.requireNonNull(dayCount, "floatingDayCount");
            return made("floatingDayCount");
        }

        /// Sets the time between the fixed payments, in place of the type's.
        ///
        /// @param period the period.
        /// @return this builder.
        public Builder setFixedPeriod(final Period period) {
            this.fixedPeriod = Objects.requireNonNull(period, "fixedPeriod");
            return made("fixedPeriod");
        }

        /// Sets the time between the floating payments, in place of the type's.
        ///
        /// @param period the period.
        /// @return this builder.
        public Builder setFloatingPeriod(final Period period) {
            this.floatingPeriod = Objects.requireNonNull(period, "floatingPeriod");
            return made("floatingPeriod");
        }

        /// Sets how the end of a period moves to a business day, in place of the type's.
        ///
        /// @param dateAdjustmentArg the adjustment.
        /// @return this builder.
        public Builder setDateAdjustment(final DateAdjustment dateAdjustmentArg) {
            this.dateAdjustment = Objects.requireNonNull(dateAdjustmentArg, "dateAdjustment");
            return made("dateAdjustment");
        }

        /// Sets the day that the periods end on, in place of the type's.
        ///
        /// @param rollConventionArg the roll convention.
        /// @return this builder.
        public Builder setRollConvention(final RollConvention rollConventionArg) {
            this.rollConvention = Objects.requireNonNull(rollConventionArg, "rollConvention");
            return made("rollConvention");
        }

        /// Sets the business days from the end of a period to its payment, in place of the type's.
        ///
        /// @param paymentLagArg the days, 0 or more.
        /// @return this builder.
        public Builder setPaymentLag(final int paymentLagArg) {
            this.paymentLag = paymentLagArg;
            return made("paymentLag");
        }

        /// Sets whether interest runs to the end of a period once that is moved to a business day, in place of the
        /// type's.
        ///
        /// @param interestFollowsAdjustmentArg whether it does.
        /// @return this builder.
        public Builder setInterestFollowsAdjustment(final boolean interestFollowsAdjustmentArg) {
            this.interestFollowsAdjustment = interestFollowsAdjustmentArg;
            return made("interestFollowsAdjustment");
        }

        /// Sets the symbol that a scenario holds the index's path under, in place of the type's.
        ///
        /// @param indexArg the symbol.
        /// @return this builder.
        public Builder setIndex(final Symbol<RatePath> indexArg) {
            this.index = Objects.requireNonNull(indexArg, "index");
            return made("index");
        }

        /// Sets how the floating leg observes its index, in place of the type's.
        ///
        /// @param observationArg the observation.
        /// @return this builder.
        public Builder setObservation(final RateObservation observationArg) {
            this.observation = Objects.requireNonNull(observationArg, "observation");
            return made("observation");
        }

        private Builder made(final String setting) {
            given.add(setting);
            return this;
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            return new Builder(this);
        }

        /// Builds the swap.
        ///
        /// @return the swap.
        /// @throws IncompleteBuilderException naming a setting that is needed and was not made.
        /// @throws IllegalArgumentException naming `legs` and the settings given beside them, settings that only a
        ///         type's legs are made of, a convention that the type has no source for and the caller did not set, or
        ///         a part that [SwapTerms] or [Leg] refuses.
        @Override
        public Swap build() {
            final Market market = required(getMarket().orElse(null), "market");
            final Calendar calendar = getHolidayCalendar().orElseGet(market::getDefaultCalendar);
            final Set<String> ofLegs = new TreeSet<>(given);
            ofLegs.removeAll(Set.of("market", "holidayCalendar"));
            if (!legs.isEmpty() && !ofLegs.isEmpty()) {
                throw new IllegalArgumentException("legs: they are given whole, so " + ofLegs + " cannot be set too");
            }
            if (type != null) {
                checkSourced(type);
            } else if (legs.isEmpty()) {
                if (!ofLegs.isEmpty()) {
                    throw new IllegalArgumentException(ofLegs + ": a swap of no type takes its legs whole, by setLegs");
                }
                throw new IncompleteBuilderException("legs are required for a swap of no type");
            }
            final List<Leg> made = legs.isEmpty() && type != null ? typedLegs(type, calendar) : legs;
            return new Swap(new SwapTerms(market, made, calendar), copy());
        }

        private void checkSourced(final SwapType swapType) {
            final List<TermsSetting> missing = swapType.getUnsourced().stream()
                    .filter(setting -> !isAnswered(setting)).sorted().toList();
            if (!missing.isEmpty()) {
                throw new IllegalArgumentException(swapType + " has no source for " + missing + ": set them");
            }
        }

        /// Whether the caller has answered for a convention. Legs given whole answer for all but the market's own.
        private boolean isAnswered(final TermsSetting setting) {
            if (!legs.isEmpty() && setting != TermsSetting.SETTLEMENT_LAG) {
                return true;
            }
            return switch (setting) {
                case COUPON_DAY_COUNT -> given.containsAll(Set.of("fixedDayCount", "floatingDayCount"));
                case COUPON_FREQUENCY -> given.containsAll(Set.of("fixedPeriod", "floatingPeriod"));
                case DATE_ADJUSTMENT -> given.contains("dateAdjustment");
                case ROLL_CONVENTION -> given.contains("rollConvention");
                case PAYMENT_CALENDAR -> given.contains("holidayCalendar") || given.contains("market");
                case SETTLEMENT_LAG -> given.contains("market");
                case PAYMENT_LAG -> given.contains("paymentLag");
                case ACCRUAL_DATES -> given.contains("interestFollowsAdjustment");
                case INDEX_OBSERVATION -> given.contains("observation");
                // A swap has none of these, so no type of swap asks for them.
                case ACCRUAL_DAY_COUNT, YIELD_BASIS, REDEMPTION_ADJUSTMENT, EX_COUPON, QUOTATION, SETTLEMENT_ROUNDING ->
                        true;
            };
        }

        private List<Leg> typedLegs(final SwapType swapType, final Calendar calendar) {
            final Side side = required(fixedSide, "fixedSide");
            final double rate = required(fixedRate, "fixedRate");
            final InterestRateBasis fixedBasis = swapType.getFixedCoupon().basis();
            final CouponTerms fixed = swapType.getFixedCoupon().toBuilder().setRate(rate)
                    .setBasis(fixedDayCount == null ? fixedBasis : fixedBasis.withDayCount(fixedDayCount)).build();
            final FloatingCouponTerms coupon = swapType.getFloatingCoupon();
            final IndexedRate indexed = coupon.rate().withSpread(floatingSpread);
            final CouponTerms floating = new FloatingCouponTerms(index == null ? indexed : new IndexedRate(index,
                    indexed.multiplier(), indexed.spread(), indexed.cap(), indexed.floor(), indexed.limitLevel()),
                    floatingDayCount == null ? coupon.basis() : coupon.basis().withDayCount(floatingDayCount),
                    Optional.ofNullable(observation).orElse(coupon.observation()));
            return List.of(
                    leg(swapType, side, fixed, schedule(swapType.getFixedSchedule(), fixedPeriod, calendar)),
                    leg(swapType, side == Side.PAY ? Side.RECEIVE : Side.PAY, floating,
                            schedule(swapType.getFloatingSchedule(), floatingPeriod, calendar)));
        }

        private ScheduleTerms schedule(final ScheduleTerms ofType, final @Nullable Period period,
                final Calendar calendar) {
            final ScheduleTerms.Builder schedule = ofType.toBuilder().setCalendar(calendar);
            if (period != null) {
                schedule.setPeriod(period);
            }
            if (dateAdjustment != null) {
                schedule.setCouponAdjustment(dateAdjustment).setRedemptionAdjustment(dateAdjustment);
            }
            if (rollConvention != null) {
                schedule.setRoll(rollConvention);
            }
            if (paymentLag != null) {
                schedule.setPaymentLag(paymentLag);
            }
            if (interestFollowsAdjustment != null) {
                schedule.setInterestFollowsAdjustment(interestFollowsAdjustment);
            }
            return schedule.build();
        }

        private Leg leg(final SwapType swapType, final Side side, final CouponTerms coupon,
                final ScheduleTerms schedule) {
            final LocalDate start = required(startDate, "startDate");
            return Leg.builder().setSide(side).setCurrency(swapType.getMarket().getCurrency()).setNotional(notional)
                    .setStartDate(start).setMaturityDate(required(maturityDate, "maturityDate"))
                    .addCoupons(new CouponSegment(start, coupon, schedule)).setPrincipal(new NotionalOnly()).build();
        }

        private static <T> T required(final @Nullable T value, final String name) {
            if (value == null) {
                throw new IncompleteBuilderException(name + " is required");
            }
            return value;
        }
    }
}
