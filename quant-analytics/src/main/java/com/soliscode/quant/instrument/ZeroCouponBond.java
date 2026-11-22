/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.calc.CashflowYieldToWorstCalculations;
import com.soliscode.quant.calc.DiscountBondYieldCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.YieldBasisRule;
import com.soliscode.quant.market.ZeroCouponConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.option.WithOptionsBuilder;
import com.soliscode.quant.pricing.PricingTerms;
import com.soliscode.quant.pricing.TimeMeasure;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.rate.SimpleFractionCompounding;
import com.soliscode.quant.schedule.PeriodicSchedule;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * A bond that does not pay interest to the holder and is sold at a discount to face value.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ZeroCouponBond extends AbstractBond implements FixedRateBond {

    private final CashflowSchedule cashflows;
    /** The principal, paid on the maturity date adjusted to a business day and scheduled on the maturity date. */
    private final FullPrincipalPayment principal;
    private final DateAdjustment dateAdjustment;
    private final List<EmbeddedOption> options;
    /**
     * The options as the caller gave them, before the market's days of notice after trade, which a copy of the bond
     * starts from.
     */
    private final List<EmbeddedOption> givenOptions;
    private final OptionConvention optionConvention;
    private final List<LocalDate> periodDates;
    private final boolean yieldBasisGiven;

    /**
     * Fields constructor for {@code ZeroCouponBond} objects whose yield basis is given, and used as given. This is to
     * be called by subclasses. To construct a zero coupon bond, use the builder {@code ZeroCouponBond.BuilderBase}.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is made.
     * @param calendar              Calendar used to define the business days for the market.
     * @param yieldBasis            Basis used for computing the yield.
     * @param originalNotional      The original notional amount for the bond.
     * @param offeringYield         Yield of the bond based upon it's offering price.
     * @param offeringPrice         Price at offering.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @param optionsArg            The embedded options for the bond.
     * @param optionConventionArg   The convention used to determine how to handle embedded options during calculation.
     */
    protected ZeroCouponBond(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
                             final Calendar calendar, final InterestRateBasis yieldBasis,
                             final double originalNotional, final double offeringYield, final double offeringPrice,
                             final PriceConvention priceConvention, final List<EmbeddedOption> optionsArg,
                             final OptionConvention optionConventionArg) {
        this(market, firstSettleDate, maturityDate, calendar, Optional.of(yieldBasis), originalNotional,
                offeringYield, offeringPrice, priceConvention, optionsArg, optionConventionArg);
    }

    /**
     * Fields constructor for {@code ZeroCouponBond} objects whose yield basis is given, and used as given, paid on
     * the maturity date adjusted by the date adjustment given (F-006 design section 11.1); otherwise as the
     * constructor without it, which takes the market's default date adjustment.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is scheduled.
     * @param calendar              Calendar used to define the business days for the market.
     * @param dateAdjustmentArg     The date adjustment that moves the principal's payment to a business day.
     * @param yieldBasis            Basis used for computing the yield.
     * @param originalNotional      The original notional amount for the bond.
     * @param offeringYield         Yield of the bond based upon it's offering price.
     * @param offeringPrice         Price at offering.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @param optionsArg            The embedded options for the bond.
     * @param optionConventionArg   The convention used to determine how to handle embedded options during calculation.
     * @throws NullPointerException if an argument is {@code null}.
     */
    protected ZeroCouponBond(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
                             final Calendar calendar, final DateAdjustment dateAdjustmentArg,
                             final InterestRateBasis yieldBasis, final double originalNotional,
                             final double offeringYield, final double offeringPrice,
                             final PriceConvention priceConvention, final List<EmbeddedOption> optionsArg,
                             final OptionConvention optionConventionArg) {
        this(market, firstSettleDate, maturityDate, calendar, dateAdjustmentArg, Optional.of(yieldBasis),
                originalNotional, offeringYield, offeringPrice, priceConvention, optionsArg, optionConventionArg);
    }

    /**
     * Fields constructor for {@code ZeroCouponBond} objects that take their market's zero-coupon convention
     * ({@link ZeroCouponConvention}, F-006 design sections 3.6 and 9) when they are built. This is to be called by
     * subclasses. To construct a zero coupon bond, use the builder {@code ZeroCouponBond.BuilderBase}.
     * <p>
     * With no yield basis given, the bond's original term, from its first settlement (issue) date to maturity, fixes
     * its basis for every settlement date (requirements D-3): within the convention's short-term limit, the
     * convention's short-term basis made from the issue date at its frequency ({@link YieldBasisRule}; for US
     * Treasury bills {@link SimpleFractionCompounding} on actual days over y, 31 CFR Part 356, Appendix B, Section
     * VI.D); otherwise, with the discount time in coupon periods, the convention's compounding (the market's yield
     * compounding by default) at its frequency over quasi-coupon periods counted back from maturity
     * ({@link PeriodicSchedule#couponPeriodDayCount}, on the convention's period day count, the market's coupon day
     * count by default, and the market convention's period length), with the final-period basis of the convention's
     * final-period compounding, if any; otherwise
     * the market's default yield basis, as before F-006. A yield basis given is used as given. With the discount
     * time in coupon periods the quasi-coupon dates bound the final periods of the calculation
     * ({@link DiscountBondYieldCalculations}). Every option whose style was given no days of notice after trade
     * takes the market convention's ({@link EmbeddedOption#withMarketNoticeAfterTradeDays(int)}).
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance, its issue date.
     * @param maturityDate          Date the bond matures and the final principal payment is made.
     * @param calendar              Calendar used to define the business days for the market.
     * @param yieldBasis            Basis used for computing the yield, or empty to take it from the market's
     *                              convention.
     * @param originalNotional      The original notional amount for the bond.
     * @param offeringYield         Yield of the bond based upon it's offering price.
     * @param offeringPrice         Price at offering.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @param optionsArg            The embedded options for the bond.
     * @param optionConventionArg   The convention used to determine how to handle embedded options during calculation.
     * @throws NullPointerException if an argument is {@code null}.
     */
    protected ZeroCouponBond(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
                             final Calendar calendar, final Optional<InterestRateBasis> yieldBasis,
                             final double originalNotional, final double offeringYield, final double offeringPrice,
                             final PriceConvention priceConvention, final List<EmbeddedOption> optionsArg,
                             final OptionConvention optionConventionArg) {
        this(market, firstSettleDate, maturityDate, calendar, defaultDateAdjustment(market), yieldBasis,
                originalNotional, offeringYield, offeringPrice, priceConvention, optionsArg, optionConventionArg);
    }

    /**
     * Fields constructor for {@code ZeroCouponBond} objects that take their market's zero-coupon convention when they
     * are built, paid on the maturity date adjusted by the date adjustment given on the bond's payment calendar (its
     * calendar, or its market's payment calendar when its calendar is the market's default; F-006 design section
     * 11.1); otherwise as the constructor without it, which takes the market's default date adjustment. The
     * principal is scheduled on the maturity date, and the market convention chooses which of its dates it is
     * discounted to ({@link MarketConvention#getDiscountTo()}).
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance, its issue date.
     * @param maturityDate          Date the bond matures and the final principal payment is scheduled.
     * @param calendar              Calendar used to define the business days for the market.
     * @param dateAdjustmentArg     The date adjustment that moves the principal's payment to a business day.
     * @param yieldBasis            Basis used for computing the yield, or empty to take it from the market's
     *                              convention.
     * @param originalNotional      The original notional amount for the bond.
     * @param offeringYield         Yield of the bond based upon it's offering price.
     * @param offeringPrice         Price at offering.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @param optionsArg            The embedded options for the bond.
     * @param optionConventionArg   The convention used to determine how to handle embedded options during calculation.
     * @throws NullPointerException if an argument is {@code null}.
     */
    protected ZeroCouponBond(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
                             final Calendar calendar, final DateAdjustment dateAdjustmentArg,
                             final Optional<InterestRateBasis> yieldBasis, final double originalNotional,
                             final double offeringYield, final double offeringPrice,
                             final PriceConvention priceConvention, final List<EmbeddedOption> optionsArg,
                             final OptionConvention optionConventionArg) {
        this(market, firstSettleDate, maturityDate, calendar, dateAdjustmentArg, originalNotional, offeringYield,
                offeringPrice, priceConvention, optionConventionArg,
                zeroTerms(market, firstSettleDate, maturityDate, yieldBasis, optionsArg));
    }

    private ZeroCouponBond(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
                           final Calendar calendar, final DateAdjustment dateAdjustmentArg,
                           final double originalNotional, final double offeringYield, final double offeringPrice,
                           final PriceConvention priceConvention, final OptionConvention optionConventionArg,
                           final ZeroTerms terms) {
        super(market, firstSettleDate, maturityDate, calendar, terms.yieldBasis(), originalNotional,
                offeringYield, offeringPrice, priceConvention);
        Preconditions.notNull(optionConventionArg);

        // The principal is paid on a business day and scheduled on the maturity date (F-006 design section 11.1).
        this.dateAdjustment = Objects.requireNonNull(dateAdjustmentArg, "dateAdjustment");
        this.principal = new FullPrincipalPayment(paymentDate(market, calendar, dateAdjustmentArg, maturityDate),
                maturityDate);
        this.cashflows = CashflowSchedule.of(Collections.singletonList(principal), originalNotional);

        this.options = terms.options();
        this.givenOptions = terms.givenOptions();
        this.optionConvention = optionConventionArg;
        this.periodDates = terms.periodDates();
        this.yieldBasisGiven = terms.yieldBasisGiven();
    }

    /**
     * Constructor to create a copy of a zero coupon bond with a different option convention.
     *
     * @param other the bond to copy.
     * @param convention the option convention to use.
     */
    protected ZeroCouponBond(final ZeroCouponBond other, final OptionConvention convention) {
        super(other);
        Preconditions.notNull(convention);
        this.cashflows = other.cashflows;
        this.principal = other.principal;
        this.dateAdjustment = other.dateAdjustment;
        this.options = other.options;
        this.givenOptions = other.givenOptions;
        this.optionConvention = convention;
        this.periodDates = other.periodDates;
        this.yieldBasisGiven = other.yieldBasisGiven;
    }

    // The market's default date adjustment, for the constructors that take none.
    private static DateAdjustment defaultDateAdjustment(final BondMarket market) {
        return Objects.requireNonNull(market, "market").getDefaultDateAdjustment();
    }

    /** What a zero is built from its market's convention: its yield basis, quasi-coupon dates and options. */
    private record ZeroTerms(InterestRateBasis yieldBasis, List<LocalDate> periodDates, List<EmbeddedOption> options,
            List<EmbeddedOption> givenOptions, boolean yieldBasisGiven) {
    }

    // Each choice here is made from the zero-coupon convention's parameters and the bond's own dates when it is built;
    // the calculation that later uses the result does not know what kind of bond it is (F-006 design 3.6).
    private static ZeroTerms zeroTerms(final BondMarket market, final LocalDate firstSettleDate,
            final LocalDate maturityDate, final Optional<InterestRateBasis> givenYieldBasis,
            final List<EmbeddedOption> options) {
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(firstSettleDate, "firstSettleDate");
        Objects.requireNonNull(maturityDate, "maturityDate");
        Objects.requireNonNull(givenYieldBasis, "yieldBasis");
        Objects.requireNonNull(options, "options");
        final MarketConvention convention = market.getMarketConvention();
        final ZeroCouponConvention zero = convention.getZeroCouponConvention();
        final Frequency frequency = zero.getFrequency();

        final boolean couponPeriods = zero.getDiscountTime() == MarketConvention.DiscountTime.COUPON_PERIODS;
        final DayCount periodDayCount = zero.getPeriodDayCount()
                .orElseGet(() -> market.getDefaultCouponRateBasis().getDayCount());
        final Optional<CouponPeriodDayCount> quasiPeriods = couponPeriods
                ? Optional.of(PeriodicSchedule.builder()
                        .setEffectiveDate(firstSettleDate)
                        .setTerminationDate(maturityDate)
                        .setPeriod(frequency)
                        .setRollConvention(market.getDefaultRollConvention())
                        .build()
                        .couponPeriodDayCount(periodDayCount, convention.getPeriodLength()))
                : Optional.empty();
        final List<LocalDate> periodDates = quasiPeriods
                .map(periods -> quasiCouponDates(periods, firstSettleDate, maturityDate))
                .orElse(List.of());

        // The original term is fixed when the bond is built, so its basis is the same for every settlement date.
        final Optional<YieldBasisRule> shortTermBasis = zero.getShortTermLimit()
                .filter(limit -> !maturityDate.isAfter(firstSettleDate.plus(limit)))
                .flatMap(limit -> zero.getShortTermBasis());
        final Compounding compounding = zero.getCompounding()
                .orElseGet(() -> market.getDefaultYieldBasis().getCompounding());
        final InterestRateBasis yieldBasis = givenYieldBasis.orElseGet(() -> {
            if (shortTermBasis.isPresent()) {
                return shortTermBasis.get().basisFor(firstSettleDate, periodDayCount, frequency);
            }
            return quasiPeriods
                    .map(periods -> new InterestRateBasis(periods, compounding, frequency,
                            zero.getFinalPeriodCompounding()
                                    .map(last -> new InterestRateBasis(periods, last, frequency))
                                    .orElse(null)))
                    .orElseGet(market::getDefaultYieldBasis);
        });

        final int noticeAfterTradeDays = convention.getNoticeAfterTradeDays();
        final List<EmbeddedOption> withNotice = options.stream()
                .map(option -> withMarketNoticeAfterTrade(option, noticeAfterTradeDays))
                .toList();
        return new ZeroTerms(yieldBasis, periodDates, withNotice, List.copyOf(options), givenYieldBasis.isPresent());
    }

    // The quasi-coupon dates from the last on or before the issue date to the first on or after maturity, in order.
    private static List<LocalDate> quasiCouponDates(final CouponPeriodDayCount periods, final LocalDate issueDate,
            final LocalDate maturityDate) {
        long first = 0;
        while (periods.couponDate(first).isAfter(issueDate)) {
            first--;
        }
        long last = first;
        while (periods.couponDate(last).isBefore(maturityDate)) {
            last++;
        }
        final List<LocalDate> dates = new ArrayList<>();
        for (long k = first; k <= last; k++) {
            dates.add(periods.couponDate(k));
        }
        return List.copyOf(dates);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Bond withOptionConvention(final OptionConvention convention) {
        return new ZeroCouponBond(this, convention);
    }

    /**
     * The date adjustment that moves the principal's payment from the maturity date to a business day (F-006 design
     * section 11.1).
     *
     * @return the date adjustment.
     */
    public final DateAdjustment getDateAdjustment() {
        return dateAdjustment;
    }

    /**
     * {@inheritDoc} Its times are measured as a discount bond's, by its market's zero-coupon convention, with its
     * quasi-coupon dates (F-001 requirements R-03).
     */
    @Override
    public PricingTerms getPricingTerms() {
        return pricingTermsBuilder()
                .setTimeMeasure(TimeMeasure.discountBond(periodDates,
                        getMarket().getMarketConvention().getZeroCouponConvention()))
                .build();
    }

    /**
     * The bond's quasi-coupon dates, which bound the final periods of its yield basis's final-period basis: empty
     * unless its market's zero-coupon convention measures time in coupon periods (F-006 design section 3.6).
     *
     * @return the quasi-coupon dates, in increasing order.
     */
    public final List<LocalDate> getPeriodDates() {
        return periodDates;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}.
     */
    @Override
    public final double presentValueFromYield(final YieldQuote quote, final Scenario scenario) {
        return DiscountBondYieldCalculations.presentValueFromYield(principal, discountTo(), getOriginalNotional(),
                quote.getValue(), yieldBasisOf(quote), quote.getTradeDate(), quote.getSettleDate(), periodDates,
                options, optionConvention);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}.
     */
    @Override
    public final double priceFromYield(final YieldQuote quote, final Scenario scenario) {
        return DiscountBondYieldCalculations.priceFromYield(principal, discountTo(), getOriginalNotional(),
                quote.getValue(), yieldBasisOf(quote), quote.getTradeDate(), quote.getSettleDate(), periodDates,
                options, getOptionConvention());
    }

    /**
     * {@inheritDoc}.
     */
    @Override
    public final YieldAnalysis priceAnalysisFromYield(final YieldQuote quote, final Scenario scenario) {
        return DiscountBondYieldCalculations.priceFromYieldAnalysis(principal, discountTo(), getOriginalNotional(),
                quote.getValue(), yieldBasisOf(quote), quote.getTradeDate(), quote.getSettleDate(), periodDates,
                options, getOptionConvention());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}.
     * The yield is solved, where it must be, with the market convention's solver configuration, and a closed-form
     * yield is bounded by it; a convention that sets none solves with the default and bounds no closed form.
     */
    @Override
    public final double yieldFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldFromPrice(quote, scenario, config))
                .orElseGet(() -> DiscountBondYieldCalculations.yieldFromPrice(principal,
                        discountTo(), getOriginalNotional(), quote.getValue(), getYieldBasis(), quote.getTradeDate(),
                        quote.getSettleDate(), periodDates, options, getOptionConvention()));
    }

    /**
     * {@inheritDoc}.
     */
    @Override
    public final double yieldFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return DiscountBondYieldCalculations.yieldFromPrice(principal, discountTo(), getOriginalNotional(),
                quote.getValue(), getYieldBasis(), quote.getTradeDate(), quote.getSettleDate(), periodDates, options,
                getOptionConvention(), solverConfig);
    }

    /**
     * {@inheritDoc}.
     */
    @Override
    public final double yieldFromPrice(final PriceQuote quote, final InterestRateBasis basis,
            final Scenario scenario) {
        final InterestRateBasis given = Objects.requireNonNull(basis, "basis");
        return marketYieldSolverConfig()
                .map(config -> DiscountBondYieldCalculations.yieldFromPrice(principal, discountTo(),
                        getOriginalNotional(), quote.getValue(), given, quote.getTradeDate(), quote.getSettleDate(),
                        periodDates, options, getOptionConvention(), config))
                .orElseGet(() -> DiscountBondYieldCalculations.yieldFromPrice(principal, discountTo(),
                        getOriginalNotional(), quote.getValue(), given, quote.getTradeDate(), quote.getSettleDate(),
                        periodDates, options, getOptionConvention()));
    }

    /**
     * {@inheritDoc}.
     * The yield is solved, where it must be, with the market convention's solver configuration, and a closed-form
     * yield is bounded by it; a convention that sets none solves with the default and bounds no closed form.
     */
    @Override
    public final YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldAnalysisFromPrice(quote, scenario, config))
                .orElseGet(() -> DiscountBondYieldCalculations.yieldFromPriceAnalysis(principal,
                        discountTo(), getOriginalNotional(), quote.getValue(), getYieldBasis(), quote.getTradeDate(),
                        quote.getSettleDate(), periodDates, options, getOptionConvention()));
    }

    /**
     * {@inheritDoc}.
     */
    @Override
    public final YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return DiscountBondYieldCalculations.yieldFromPriceAnalysis(principal, discountTo(), getOriginalNotional(),
                quote.getValue(), getYieldBasis(), quote.getTradeDate(), quote.getSettleDate(), periodDates, options,
                getOptionConvention(), solverConfig);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield to Worst
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     * Each redemption is priced by the zero's walk on its period dates, as {@link #priceFromYield} prices
     * (F-006 design section 12.4).
     */
    @Override
    public final double priceFromYieldToWorst(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldToWorstCalculations.priceFromYieldToWorst(principal, discountTo(), getOriginalNotional(),
                quote.getValue(), yieldBasisOf(quote), quote.getTradeDate(), quote.getSettleDate(), periodDates,
                options);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final YieldAnalysis priceAnalysisFromYieldToWorst(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldToWorstCalculations.priceFromYieldToWorstAnalysis(principal, discountTo(),
                getOriginalNotional(), quote.getValue(), yieldBasisOf(quote), quote.getTradeDate(),
                quote.getSettleDate(), periodDates, options);
    }

    /**
     * {@inheritDoc}
     * The yield is solved, where it must be, with the market convention's solver configuration, and a closed-form
     * yield is bounded by it; a convention that sets none solves with the default and bounds no closed form.
     */
    @Override
    public final double yieldToWorstFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldToWorstFromPrice(quote, scenario, config))
                .orElseGet(() -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(principal, discountTo(),
                        getOriginalNotional(), quote.getValue(), getYieldBasis(), quote.getTradeDate(),
                        quote.getSettleDate(), periodDates, options));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final double yieldToWorstFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return CashflowYieldToWorstCalculations.yieldToWorstFromPrice(principal, discountTo(), getOriginalNotional(),
                quote.getValue(), getYieldBasis(), quote.getTradeDate(), quote.getSettleDate(), periodDates, options,
                solverConfig);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final double yieldToWorstFromPrice(final PriceQuote quote, final InterestRateBasis basis,
            final Scenario scenario) {
        final InterestRateBasis given = Objects.requireNonNull(basis, "basis");
        return marketYieldSolverConfig()
                .map(config -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(principal, discountTo(),
                        getOriginalNotional(), quote.getValue(), given, quote.getTradeDate(), quote.getSettleDate(),
                        periodDates, options, config))
                .orElseGet(() -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(principal, discountTo(),
                        getOriginalNotional(), quote.getValue(), given, quote.getTradeDate(), quote.getSettleDate(),
                        periodDates, options));
    }

    /**
     * {@inheritDoc}
     * The yield is solved, where it must be, with the market convention's solver configuration, and a closed-form
     * yield is bounded by it; a convention that sets none solves with the default and bounds no closed form.
     */
    @Override
    public final YieldAnalysis yieldToWorstAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldToWorstAnalysisFromPrice(quote, scenario, config))
                .orElseGet(() -> CashflowYieldToWorstCalculations.yieldToWorstFromPriceAnalysis(principal,
                        discountTo(), getOriginalNotional(), quote.getValue(), getYieldBasis(), quote.getTradeDate(),
                        quote.getSettleDate(), periodDates, options));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final YieldAnalysis yieldToWorstAnalysisFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return CashflowYieldToWorstCalculations.yieldToWorstFromPriceAnalysis(principal, discountTo(),
                getOriginalNotional(), quote.getValue(), getYieldBasis(), quote.getTradeDate(), quote.getSettleDate(),
                periodDates, options, solverConfig);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accrued Interest
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}.
     * Zero coupon bonds do not have a coupon, so this method always returns 0.0.
     * @return the value 0.0.
     */
    @Override
    public double accruedInterest(final LocalDate settleDate, final Scenario scenario) {
        return 0.0;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Other
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Computes the compound accreted value of for the bond on the accretion date.
     *
     * @param accretionDate the date to compute the accretion for.
     * @return The compound accreted value.
     */
    public final double compoundAccretedValue(final LocalDate accretionDate) {
        return compoundAccretedValue(accretionDate, getOfferingYield(), getMaturityDate(), getOriginalNotional(),
                getYieldBasis().getDayCount());
    }

    static double compoundAccretedValue(final LocalDate accretionDate, final double offeringYield,
            final LocalDate maturityDate, final double notional, final DayCount dayCount) {
        double y = offeringYield;
        double yf = dayCount.yearFraction(accretionDate, maturityDate);
        return notional / Math.pow(1 + (y / 2), yf * 2);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Accessors
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}.
     */
    @Override
    public final CashflowSchedule getCashflows() {
        return cashflows;
    }

    /**
     * {@inheritDoc}.
     */
    @Override
    public final List<EmbeddedOption> getOptions() {
        return options;
    }

    /**
     * {@inheritDoc}.
     */
    @Override
    public OptionConvention getOptionConvention() {
        return optionConvention;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Builder
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Creates a new builder or {@code ZeroCouponBond}.
     * @return An instance of the builder.
     */
    public static ZeroCouponBond.BuilderBase newBuilder() {
        return new ZeroCouponBond.BuilderBase();
    }

    /**
     * The interface for {@code ZeroCouponBond} builder classes.
     *
     * @param <B> The builder class of the bond class that will be instantiated.
     * @param <I> The bond class that will be instantiated.
     */
    public interface Builder<B extends Builder<B, I>, I extends ZeroCouponBond>
        extends Bond.Builder<B, I>, WithOptionsBuilder<B> {
    }

    /**
     * A builder for {@code ZeroCouponBond}. This class is a base class for builders of subclasses of
     * {@code ZeroCouponBond}, to simplify implementation. Subclasses will need to support any additional
     * fields as well as override the {@code build()} method for the subclass.
     *
     * @param <B> The builder class of the bond class that will be instantiated.
     * @param <I> The bond class that will be instantiated.
     */
    protected abstract static class AbstractBuilder<B extends Builder<B, I>, I extends ZeroCouponBond>
            extends AbstractBond.Builder<B, I> implements Builder<B, I> {

        private List<EmbeddedOption> options = new ArrayList<>();
        private Optional<OptionConvention> optionConventionOption = Optional.empty();
        private Optional<DateAdjustment> dateAdjustmentOption = Optional.empty();

        /**
         * Default constructor for the builder.
         */
        protected AbstractBuilder() {
            super();
        }

        /**
         * Copy constructor for the builder.
         *
         * @param other The builder to copy.
         * @throws NullPointerException if the {@code other} argument is null.
         */
        protected AbstractBuilder(final AbstractBuilder<B, I> other) {
            super(other);
            this.options = new ArrayList<>(other.options);
            this.optionConventionOption = other.optionConventionOption;
            this.dateAdjustmentOption = other.dateAdjustmentOption;
        }

        /**
         * A constructor that creates in instance of the builder initialized with the values from
         * the fields in an instance of {@code ZeroCouponBond}. This is used to implement the {@link #copy()} method.
         *
         * @param bond the bond to use to initialize the builder.
         * @throws NullPointerException if the {@code bond} argument is null.
         */
        protected AbstractBuilder(final I bond) {
            super(bond);
            // The options as the caller gave them, so that the copy takes its market's days of notice after trade
            // when it is built.
            this.options = new ArrayList<>(((ZeroCouponBond) bond).givenOptions);
            this.optionConventionOption = Optional.of(bond.getOptionConvention());
            this.dateAdjustmentOption = Optional.of(bond.getDateAdjustment());
            // A basis the bond took from its market's convention is the market's again, so that the copy takes it
            // from the convention when it is built.
            if (!((ZeroCouponBond) bond).yieldBasisGiven) {
                setYieldBasisFromMarket(bond.getMarket().getDefaultYieldBasis());
            }
        }

        /**
         * {@inheritDoc}
         * <p>
         * The bond also takes the market's default option convention ({@link BondMarket#getDefaultOptionConvention()},
         * F-006 design section 4), as it takes the market's yield basis; a convention set after the market is the
         * bond's.
         * <p>
         * It resets the option convention and the date adjustment: one set before it, or copied from a bond, is
         * replaced by the market's default. Set them after {@code setMarket} (the user's decision, #44; F-006 design
         * 10.6 and 11.1).
         */
        @Override
        public B setMarket(final BondMarket market) {
            super.setMarket(market);
            optionConventionOption = Optional.of(market.getDefaultOptionConvention());
            dateAdjustmentOption = Optional.of(market.getDefaultDateAdjustment());
            return self();
        }

        /**
         * Sets the date adjustment that moves the principal's payment from the maturity date to a business day of
         * the bond's payment calendar (F-006 design section 11.1). A bond with none set takes its market's default
         * ({@link BondMarket#getDefaultDateAdjustment()}).
         *
         * @param dateAdjustment the date adjustment.
         * @return this builder.
         * @throws NullPointerException if {@code dateAdjustment} is {@code null}.
         */
        public B setDateAdjustment(final DateAdjustment dateAdjustment) {
            this.dateAdjustmentOption = Optional.of(Objects.requireNonNull(dateAdjustment, "dateAdjustment"));
            return self();
        }

        /**
         * Gets the date adjustment, if one has been set into the builder.
         *
         * @return the date adjustment.
         */
        public Optional<DateAdjustment> getDateAdjustment() {
            return dateAdjustmentOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B addOption(final EmbeddedOption option) {
            options.add(option);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public List<EmbeddedOption> getOptions() {
            return options;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public B setOptionConvention(final OptionConvention optionConvention) {
            optionConventionOption = Optional.of(optionConvention);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<OptionConvention> getOptionConvention() {
            return optionConventionOption;
        }
    }

    /**
     * A builder for {@code ZeroCouponBond} objects.
     */
    public static class BuilderBase extends AbstractBuilder<BuilderBase, ZeroCouponBond> {

        /**
         * Default constructor for {@code ZeroCouponBond.BuilderBase} objects.
         */
        public BuilderBase() {
            super();
        }

        /**
         * Copy constructor for {@code ZeroCouponBond.BuilderBase} objects.
         *
         * @param other the builder to copy.
         */
        public BuilderBase(final BuilderBase other) {
            super(other);
        }

        /**
         * Constructor to initialize a builder from an already built object. This can be used to copy
         * the otherwise immutable object with modifications.
         *
         * @param bond the bond to initialize the builder with.
         */
        public BuilderBase(final ZeroCouponBond bond) {
            super(bond);
        }

        /**
         * {@inheritDoc}
         * @return an instance of {@code ZeroCouponBond.Builder}
         */
        @Override
        public final BuilderBase self() {
            return this;
        }

        /**
         * {@inheritDoc}
         * @return a new instance of {@code ZeroCouponBond.Builder}
         */
        @Override
        public final BuilderBase copy() {
            return new BuilderBase(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final ZeroCouponBond build() {
            BondMarket market = getMarket().orElse(Markets.DEFAULT_BOND_MARKET);

            LocalDate firstSettleDate = getFirstSettleDate().orElseThrow(() ->
                    new IncompleteBuilderException("Missing first settle date"));
            LocalDate maturityDate = getMaturityDate().orElseThrow(()
                    -> new IncompleteBuilderException("Missing maturity date"));

            double originalNotional = getOriginalNotional().orElse(DEFAULT_ORIGINAL_NOTIONAL);

            InterestRateBasis defaultYieldBasis = market.getDefaultYieldBasis();
            DayCount yieldDayCount = getYieldDayCount().orElse(defaultYieldBasis.getDayCount());
            Frequency yieldFrequency = getYieldFrequency().orElse(defaultYieldBasis.getFrequency());
            Compounding yieldCompounding = getYieldCompounding().orElse(defaultYieldBasis.getCompounding());
            // A yield basis the caller set is used as given; any other is taken from the market's convention.
            Optional<InterestRateBasis> yieldBasis = isYieldBasisGiven()
                    ? Optional.of(new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency,
                            getYieldFinalPeriodBasis().orElse(null)))
                    : Optional.empty();

            Calendar calendar = getHolidayCalendar().orElse(market.getDefaultCalendar());
            double offeringYield = getOfferingYield().orElseThrow(()
                    -> new IncompleteBuilderException("Missing offering yield"));

            double offeringPrice = getOfferingPrice().orElse(originalNotional);

            OptionConvention optionConvention = getOptionConvention().orElse(OptionConventions.ALL_OPTIMAL);
            PriceConvention priceConvention = getPriceConvention().orElse(market.getDefaultPriceConvention());

            DateAdjustment dateAdjustment = getDateAdjustment().orElse(market.getDefaultDateAdjustment());

            List<EmbeddedOption> optionList = List.copyOf(getOptions());

            return new ZeroCouponBond(market, firstSettleDate, maturityDate, calendar, dateAdjustment, yieldBasis,
                    originalNotional, offeringYield, offeringPrice, priceConvention, optionList, optionConvention);
        }
    }
}
