/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.IssueDateDayCount;

/**
 * A bond that does not pay any coupons, and pays back the original principal and interest at the maturity date.
 * It differs from a zero coupon bond in that it is not sold at a discount, it is sold close to face value and
 * pays an additional amount of interest above the original face value at maturity.
 * <p>
 * Its cash flows are one interest payment, from the first settlement (issue) date to maturity, and the principal
 * (F-006 design section 3.3, R-15). The interest paid and the interest accrued at settlement follow the accrual
 * rate's basis ({@link FixedCoupon.AmountRule#COMPOUNDED}): the notional times its accrual factor from the issue date,
 * so a {@code SIMPLE} basis pays MSRB Rule G-33(b)(i)(A)'s (DIR/B)&middot;R&middot;100 and a compounded one
 * compounds. Where the caller gives the accrual no compounding, it takes the market convention's
 * ({@link MarketConvention#getInterestAtMaturityAccrualCompounding()}), else the market's coupon basis's. Its price,
 * yield and accrued interest are those of the cash-flow present value ({@link CashflowYieldCalculations}) on its
 * yield basis (requirements D-1): under a {@code SIMPLE} yield basis on a day count measured from the issue date, the
 * price is MSRB Rule G-33(b)(i)(A)'s P = [(RV + (DIR/B)&middot;R&middot;100) / (1 + ((DIR &minus; A)/B)&middot;Y)]
 * &minus; (A/B)&middot;R&middot;100.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class InterestAtMaturityBond extends AbstractBond implements FixedRateBond {

    /** The rate of interest accrual for the bond. */
    private final FixedRate accrualRate;

    /** The cashflows paid to the holder of the bond over it's lifetime. */
    private final CashflowSchedule cashflows;

    /** Whether the yield basis was given, rather than taken from the market's convention. */
    private final boolean yieldBasisGiven;

    /** The date adjustment that moves the payment at maturity to a business day. */
    private final DateAdjustment dateAdjustment;

    /**
     * The field constructor for the bond, with a yield basis given, which is used as given. This constructor should
     * not be called directly, and the {@link Builder} class should be used instead.
     * @see InterestAtMaturityBond.Builder
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is made.
     * @param accrualRateArg        Interest accrual rate expressed as a decimal (e.g. 5% = 0.05).
     * @param notional              Notional amount (face value) of the bond.
     * @param calendar              Calendar used to define the business days for the market.
     * @param yieldBasis            Basis used for computing the yield.
     * @param offeringYield         Yield of the bond based upon it;s offering price.
     * @param offeringPrice         Price at issuance.
     * @param priceConvention       The convention used to quote the price of the bond.
     */
    public InterestAtMaturityBond(final BondMarket market, final LocalDate firstSettleDate,
                                  final LocalDate maturityDate, final FixedRate accrualRateArg, final double notional,
                                  final Calendar calendar, final InterestRateBasis yieldBasis,
                                  final double offeringYield, final double offeringPrice,
                                          final PriceConvention priceConvention) {
        this(market, firstSettleDate, maturityDate, accrualRateArg, notional, calendar, Optional.of(yieldBasis),
                offeringYield, offeringPrice, priceConvention);
    }

    /**
     * The field constructor for the bond, with a yield basis given, which is used as given, paid at maturity on the
     * date the date adjustment given moves it to (F-006 design section 11.1); otherwise as the constructor without
     * it, which takes the market's default date adjustment. This constructor should not be called directly, and the
     * {@link Builder} class should be used instead.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is scheduled.
     * @param accrualRateArg        Interest accrual rate expressed as a decimal (e.g. 5% = 0.05).
     * @param notional              Notional amount (face value) of the bond.
     * @param calendar              Calendar used to define the business days for the market.
     * @param dateAdjustmentArg     The date adjustment that moves the payment at maturity to a business day.
     * @param yieldBasis            Basis used for computing the yield.
     * @param offeringYield         Yield of the bond based upon it;s offering price.
     * @param offeringPrice         Price at issuance.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public InterestAtMaturityBond(final BondMarket market, final LocalDate firstSettleDate,
                                  final LocalDate maturityDate, final FixedRate accrualRateArg, final double notional,
                                  final Calendar calendar, final DateAdjustment dateAdjustmentArg,
                                  final InterestRateBasis yieldBasis, final double offeringYield,
                                  final double offeringPrice, final PriceConvention priceConvention) {
        this(market, firstSettleDate, maturityDate, accrualRateArg, notional, calendar, dateAdjustmentArg,
                Optional.of(yieldBasis), offeringYield, offeringPrice, priceConvention);
    }

    /**
     * The field constructor for the bond, which takes its yield basis from its market's convention when none is given
     * (F-006 design section 3.3, requirements R-15). This constructor should not be called directly, and the
     * {@link Builder} class should be used instead.
     * <p>
     * With no yield basis given, the bond takes its market convention's interest-at-maturity basis
     * ({@link MarketConvention#getInterestAtMaturityBasis()}), made from its first settlement (issue) date and the
     * accrual rate's day count and frequency: for the US markets {@code SIMPLE} on an {@link IssueDateDayCount}, so
     * that the time from settlement to redemption is G-33(b)(i)(A)'s (DIR &minus; A)/B. A convention with none gives
     * the market's default yield basis, as before F-006.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance, its issue date.
     * @param maturityDate          Date the bond matures and the final principal payment is made.
     * @param accrualRateArg        Interest accrual rate expressed as a decimal (e.g. 5% = 0.05).
     * @param notional              Notional amount (face value) of the bond.
     * @param calendar              Calendar used to define the business days for the market.
     * @param yieldBasis            Basis used for computing the yield, or empty to take it from the market's
     *                              convention.
     * @param offeringYield         Yield of the bond based upon it;s offering price.
     * @param offeringPrice         Price at issuance.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public InterestAtMaturityBond(final BondMarket market, final LocalDate firstSettleDate,
                                  final LocalDate maturityDate, final FixedRate accrualRateArg, final double notional,
                                  final Calendar calendar, final Optional<InterestRateBasis> yieldBasis,
                                  final double offeringYield, final double offeringPrice,
                                  final PriceConvention priceConvention) {
        this(market, firstSettleDate, maturityDate, accrualRateArg, notional, calendar,
                Objects.requireNonNull(market, "market").getDefaultDateAdjustment(), yieldBasis, offeringYield,
                offeringPrice, priceConvention);
    }

    /**
     * The field constructor for the bond, which takes its yield basis from its market's convention when none is given,
     * as the constructor without a date adjustment does, and is paid at maturity on the maturity date adjusted by the
     * date adjustment given on the bond's payment calendar: its calendar, or its market's payment calendar when its
     * calendar is the market's default (F-006 design section 11.1). The interest accrues from the issue date to the
     * maturity date, and it and the principal are scheduled on the maturity date; the market convention chooses which
     * of their dates they are discounted to ({@link MarketConvention#getDiscountTo()}). This constructor should not be
     * called directly, and the {@link Builder} class should be used instead.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance, its issue date.
     * @param maturityDate          Date the bond matures and the final principal payment is scheduled.
     * @param accrualRateArg        Interest accrual rate expressed as a decimal (e.g. 5% = 0.05).
     * @param notional              Notional amount (face value) of the bond.
     * @param calendar              Calendar used to define the business days for the market.
     * @param dateAdjustmentArg     The date adjustment that moves the payment at maturity to a business day.
     * @param yieldBasis            Basis used for computing the yield, or empty to take it from the market's
     *                              convention.
     * @param offeringYield         Yield of the bond based upon it;s offering price.
     * @param offeringPrice         Price at issuance.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public InterestAtMaturityBond(final BondMarket market, final LocalDate firstSettleDate,
                                  final LocalDate maturityDate, final FixedRate accrualRateArg, final double notional,
                                  final Calendar calendar, final DateAdjustment dateAdjustmentArg,
                                  final Optional<InterestRateBasis> yieldBasis, final double offeringYield,
                                  final double offeringPrice, final PriceConvention priceConvention) {
        super(market, firstSettleDate, maturityDate, calendar,
                interestAtMaturityBasis(market, firstSettleDate, accrualRateArg, yieldBasis), notional,
                offeringYield, offeringPrice, priceConvention);

        // The interest accrues to the maturity date, and it and the principal are paid on a business day.
        final LocalDate paymentDate = paymentDate(market, calendar, dateAdjustmentArg, maturityDate);
        List<Cashflow> listOfCashflows = List.of(
                new FixedCoupon(accrualRateArg, firstSettleDate, maturityDate, paymentDate,
                        FixedCoupon.AmountRule.COMPOUNDED),
                new FullPrincipalPayment(paymentDate, maturityDate)
            );

        this.accrualRate = accrualRateArg;
        this.cashflows = CashflowSchedule.of(listOfCashflows, getOriginalNotional());
        this.yieldBasisGiven = yieldBasis.isPresent();
        this.dateAdjustment = dateAdjustmentArg;
    }

    // The yield basis given, or else the one the market's convention gives an interest-at-maturity bond; the choice is
    // the convention's parameter, made when the bond is built (F-006 design section 3.3).
    private static InterestRateBasis interestAtMaturityBasis(final BondMarket market, final LocalDate issueDate,
            final FixedRate accrualRate, final Optional<InterestRateBasis> givenYieldBasis) {
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(issueDate, "firstSettleDate");
        Objects.requireNonNull(accrualRate, "accrualRate");
        return Objects.requireNonNull(givenYieldBasis, "yieldBasis").orElseGet(() -> market.getMarketConvention()
                .getInterestAtMaturityBasis()
                .map(rule -> rule.basisFor(issueDate, accrualRate.getBasis().getDayCount(),
                        accrualRate.getBasis().getFrequency()))
                .orElseGet(market::getDefaultYieldBasis));
    }

    /**
     * {@inheritDoc}
     * Instances of {@code InterestAtMaturityBond} do not support embedded options, so this method will ignore the
     * {@code convention} argument and return the same instance of the bond.
     */
    @Override
    public Bond withOptionConvention(final OptionConvention convention) {
        return this;
    }

    /**
     * The date adjustment that moves the payment at maturity to a business day (F-006 design section 11.1).
     *
     * @return the date adjustment.
     */
    public final DateAdjustment getDateAdjustment() {
        return dateAdjustment;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public final double presentValueFromYield(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldCalculations.presentValueFromYield(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), yieldBasisOf(quote), getOptions(), getOptionConvention(), scenario, discountTo());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double priceFromYield(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldCalculations.priceFromYield(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), yieldBasisOf(quote), getOptions(), getOptionConvention(), getPriceConvention(),
                scenario, discountTo());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldAnalysis priceAnalysisFromYield(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldCalculations.priceAnalysisFromYield(cashflows, quote.getTradeDate(),
                quote.getSettleDate(), quote.getValue(), yieldBasisOf(quote), getOptions(), getOptionConvention(),
                getPriceConvention(), scenario, discountTo());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     * The yield is solved, where it must be, with the market convention's solver configuration, and the closed-form
     * yield of one payment left is bounded by it; a convention that sets none solves with the default and bounds no
     * closed form (F-006 design 10.4).
     */
    @Override
    public double yieldFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldFromPrice(quote, scenario, config))
                .orElseGet(() -> CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(),
                        quote.getSettleDate(), quote.getValue(), getYieldBasis(), getOptions(), getOptionConvention(),
                        getPriceConvention(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double yieldFromPrice(final PriceQuote quote, final Scenario scenario, final SolverConfig solverConfig) {
        return CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), getYieldBasis(), getOptions(), getOptionConvention(), getPriceConvention(), scenario,
                solverConfig, discountTo());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double yieldFromPrice(final PriceQuote quote, final InterestRateBasis basis, final Scenario scenario) {
        final InterestRateBasis given = Objects.requireNonNull(basis, "basis");
        return marketYieldSolverConfig()
                .map(config -> CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(),
                        quote.getSettleDate(), quote.getValue(), given, getOptions(), getOptionConvention(),
                        getPriceConvention(), scenario, config, discountTo()))
                .orElseGet(() -> CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(),
                        quote.getSettleDate(), quote.getValue(), given, getOptions(), getOptionConvention(),
                        getPriceConvention(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     * The yield is solved, where it must be, with the market convention's solver configuration, and the closed-form
     * yield of one payment left is bounded by it; a convention that sets none solves with the default and bounds no
     * closed form (F-006 design 10.4).
     */
    @Override
    public YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldAnalysisFromPrice(quote, scenario, config))
                .orElseGet(() -> CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, quote.getTradeDate(),
                        quote.getSettleDate(), quote.getValue(), getYieldBasis(), getOptions(), getOptionConvention(),
                        getPriceConvention(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, quote.getTradeDate(),
                quote.getSettleDate(), quote.getValue(), getYieldBasis(), getOptions(), getOptionConvention(),
                getPriceConvention(), scenario, solverConfig, discountTo());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accrued Interest
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double accruedInterest(final LocalDate settleDate, final Scenario scenario) {
        return CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accessors
    // ----------------------------------------------------------------------------------------------------------------


    /**
     * {@inheritDoc}
     */
    @Override
    public CashflowSchedule getCashflows() {
        return cashflows;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EmbeddedOption> getOptions() {
        return Collections.emptyList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OptionConvention getOptionConvention() {
        return OptionConventions.ALL_NEVER;
    }

    /**
     * Returns the rate at which interest accrues.
     *
     * @return the accrualRate
     */
    public FixedRate getAccrualRate() {
        return accrualRate;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Builder
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Creates a new builder for {@code InterestAtMaturityBond}.
     *
     * @return An instance of the builder.
     */
    public static BuilderBase newBuilder() {
        return new InterestAtMaturityBond.BuilderBase();
    }

    /**
     * Creates a new builder for {@code FixedCouponBond} initialized with the values of another instance of a bond.
     *
     * @param bond the bond to use to initialize the builder.
     * @return An instance of the builder.
     */
    public static BuilderBase newBuilder(final InterestAtMaturityBond bond) {
        return new InterestAtMaturityBond.BuilderBase(bond);
    }

    /**
     * The interface for {@code InterestAtMaturityBond} builder classes.
     *
     * @param <B> The builder class of the bond class that will be instantiated.
     * @param <I> The bond class that will be instantiated.
     */
    public interface Builder<B extends Builder<B, I>, I extends InterestAtMaturityBond> extends Bond.Builder<B, I> {

        /**
         * Sets the annual interest rate used to calculate the interest at maturity payment into the builder.
         *
         * @param annualRate The interest rate used to calculate the interest at maturity payment.
         * @return An instance of the builder.
         */
        B setAnnualRate(double annualRate);

        /**
         * Get the annual rate used for computing the interest at maturity if it has been set in to the builder.
         *
         * @return an {@code Optional} containing the annual accrual rate if it has been set into the builder
         *         and {@code Optional.empty()} if it has not.
         */
        Optional<Double> getAnnualRate();

        /**
         * Set the interest date basis used to calculate the interest at maturity payment into the builder.
         * @param accrualRateBasis The interest rate basis used to calculate the interest at maturity payment.
         * @return An instance of the builder.
         */
        B setAccrualRateBasis(InterestRateBasis accrualRateBasis);

        /**
         * Set the compounding frequency for the interest at maturity payment.
         *
         * @param accrualFrequency the compounding frequency for the interest at maturity payment.
         * @return An instance of the builder.
         */
        B setAccrualFrequency(Frequency accrualFrequency);

        /**
         * Set the day count convention used to calculate the interest at maturity payment into the builder.
         *
         * @param dayCount The day count convention used to calculate the interest at maturity payment.
         * @return An instance of the builder.
         */
        B setDayCount(DayCount dayCount);

        /**
         * Set the compounding convention used to calculate the interest at maturity payment into the builder.
         * @param compounding The compounding convention used to calculate the interest at maturity payment.
         * @return An instance of the builder.
         */
        B setCompounding(Compounding compounding);
    }

    /**
     * A builder for {@code InterestAtMaturityBond}. This class is a base class for builders of subclasses of
     * {@code InterestAtMaturityBond}, to simplify implementation. Subclasses will need to support any additional
     * fields as well as override the {@code build()} method for the subclass.
     *
     * @param <B> The builder class of the bond class that will be instantiated.
     * @param <I> The bond class that will be instantiated.
     */
    public abstract static class AbstractBuilder<B extends Builder<B, I>, I extends InterestAtMaturityBond>
             extends AbstractBond.Builder<B, I> implements Builder<B, I> {

        private Optional<Double> annualRateOption = Optional.empty();
        private Optional<DayCount> dayCountOption = Optional.empty();
        private Optional<Frequency> accrualFrequencyOption = Optional.empty();
        private Optional<Compounding> compoundingOption = Optional.empty();
        private Optional<DateAdjustment> dateAdjustmentOption = Optional.empty();

        /**
         * Default constructor for the builder.
         */
        protected AbstractBuilder() {
            super();
        }

        /**
         * Copy constructor for the builder.
         * @param other The builder to copy.
         * @throws NullPointerException if the {@code other} argument is null.
         */
        public AbstractBuilder(final AbstractBuilder<B, I> other) {
            super(other);
            annualRateOption = other.annualRateOption;
            dayCountOption = other.dayCountOption;
            accrualFrequencyOption = other.accrualFrequencyOption;
            compoundingOption = other.compoundingOption;
            dateAdjustmentOption = other.dateAdjustmentOption;
        }

        /**
         * A constructor that creates in instance of the builder initialized with the values from
         * the fields in an instance of {@code InterestAtMaturityBond}. This is used to implement the {@link #copy()}\
         * method.
         *
         * @param bond the bond to use to initialize the builder.
         * @throws NullPointerException if the {@code bond} argument is null.
         */
        public AbstractBuilder(final I bond) {
            super(bond);
            annualRateOption = Optional.of(bond.getAccrualRate().getAnnualRate());
            dayCountOption = Optional.of(bond.getAccrualRate().getBasis().getDayCount());
            accrualFrequencyOption = Optional.of(bond.getAccrualRate().getBasis().getFrequency());
            compoundingOption = Optional.of(bond.getAccrualRate().getBasis().getCompounding());
            dateAdjustmentOption = Optional.of(bond.getDateAdjustment());
            // A basis the bond took from its market's convention is the market's again, so that the copy takes it
            // from the convention when it is built.
            if (!((InterestAtMaturityBond) bond).yieldBasisGiven) {
                setYieldBasisFromMarket(bond.getMarket().getDefaultYieldBasis());
            }
        }

        /**
         * {@inheritDoc}
         * <p>
         * It resets the date adjustment: one set before it, or copied from a bond, is replaced by the market's
         * default. Set the date adjustment after {@code setMarket} (F-006 design 10.6 and 11.1).
         */
        @Override
        public B setMarket(final BondMarket market) {
            super.setMarket(market);
            dateAdjustmentOption = Optional.of(market.getDefaultDateAdjustment());
            return self();
        }

        /**
         * Sets the date adjustment that moves the payment at maturity from the maturity date to a business day of
         * the bond's payment calendar (F-006 design section 11.1). A bond with none set takes its market's default
         * ({@link BondMarket#getDefaultDateAdjustment()}).
         *
         * @param dateAdjustment the date adjustment.
         * @return this builder.
         * @throws NullPointerException if {@code dateAdjustment} is {@code null}.
         */
        public final B setDateAdjustment(final DateAdjustment dateAdjustment) {
            this.dateAdjustmentOption = Optional.of(Objects.requireNonNull(dateAdjustment, "dateAdjustment"));
            return self();
        }

        /**
         * Gets the date adjustment, if one has been set into the builder.
         *
         * @return the date adjustment.
         */
        public final Optional<DateAdjustment> getDateAdjustment() {
            return dateAdjustmentOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setAnnualRate(final double annualRate) {
            annualRateOption = Optional.of(annualRate);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Double> getAnnualRate() {
            return annualRateOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setAccrualRateBasis(final InterestRateBasis accrualRateBasis) {
            this.dayCountOption = Optional.of(accrualRateBasis.getDayCount());
            this.accrualFrequencyOption = Optional.of(accrualRateBasis.getFrequency());
            this.compoundingOption = Optional.of(accrualRateBasis.getCompounding());
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setAccrualFrequency(final Frequency accrualFrequency) {
            this.accrualFrequencyOption = Optional.of(accrualFrequency);
            return self();
        }

        /**
         * Returns the accrual frequency, if it has been set.
         *
         * @return the accrualFrequencyOption
         */
        public Optional<Frequency> getAccrualFrequency() {
            return accrualFrequencyOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setDayCount(final DayCount dayCounter) {
            this.dayCountOption = Optional.of(dayCounter);
            return self();
        }

        /**
         * Returns the day count, if it has been set.
         *
         * @return the dayCountOption
         */
        public Optional<DayCount> getDayCount() {
            return dayCountOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final B setCompounding(final Compounding compounding) {
            this.compoundingOption = Optional.of(compounding);
            return self();
        }

        /**
         * Returns the compounding method, if it has been set.
         *
         * @return the compoundingOption
         */
        public Optional<Compounding> getCompounding() {
            return compoundingOption;
        }
    }

    /**
     * A builder for {@code InterestAtMaturityBond} objects.
     */
    public static class BuilderBase extends AbstractBuilder<BuilderBase, InterestAtMaturityBond> {

        /**
         * Default constructor for {@code InterestAtMaturityBond.Builder} objects.
         */
        BuilderBase() {
            super();
        }

        /**
         * Copy constructor for {@code InterestAtMaturityBond.BuilderBase} objects.
         *
         * @param other the builder to copy.
         */
        BuilderBase(final BuilderBase other) {
            super(other);
        }

        /**
         * Constructor to initialize a builder from an already built object. This can be used to copy
         * the otherwise immutable object with modifications.
         *
         * @param bond the bond to initialize the builder with.
         */
        BuilderBase(final InterestAtMaturityBond bond) {
            super(bond);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final BuilderBase self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final BuilderBase copy() {
            return new BuilderBase(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final InterestAtMaturityBond build() {

            BondMarket market = getMarket().orElse(Markets.DEFAULT_BOND_MARKET);

            LocalDate firstSettleDate = getFirstSettleDate().orElseThrow(() ->
                    new IncompleteBuilderException("Missing first settle date"));
            LocalDate maturityDate = getMaturityDate().orElseThrow(() ->
                new IncompleteBuilderException("Missing maturity date"));

            double originalNotional = getOriginalNotional().orElse(DEFAULT_ORIGINAL_NOTIONAL);

            Calendar calendar = getHolidayCalendar().orElse(market.getDefaultCalendar());
            double offeringYield = getOfferingYield().orElseThrow(() ->
                new IncompleteBuilderException("Missing offering yield"));

            double offeringPrice = getOfferingPrice().orElse(originalNotional);

            InterestRateBasis defaultYieldBasis = market.getDefaultYieldBasis();
            DayCount yieldDayCount = getYieldDayCount().orElse(defaultYieldBasis.getDayCount());
            Frequency yieldFrequency = getYieldFrequency().orElse(defaultYieldBasis.getFrequency());
            Compounding yieldCompounding = getYieldCompounding().orElse(defaultYieldBasis.getCompounding());
            // A yield basis the caller set is used as given; any other is taken from the market's convention.
            Optional<InterestRateBasis> yieldBasis = isYieldBasisGiven()
                    ? Optional.of(new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency,
                            getYieldFinalPeriodBasis().orElse(null)))
                    : Optional.empty();

            InterestRateBasis defaultCouponBasis = market.getDefaultCouponRateBasis();
            double annualRate = getAnnualRate().orElseThrow(() ->
                new IncompleteBuilderException("Missing accrual rate"));

            DayCount dayCount = getDayCount().orElse(defaultCouponBasis.getDayCount());
            Frequency accrualFrequency = getAccrualFrequency().orElse(defaultCouponBasis.getFrequency());
            // An accrual compounding the caller did not give is the market convention's, else the coupon basis's.
            Compounding accrualCompounding = getCompounding().orElseGet(() -> market.getMarketConvention()
                    .getInterestAtMaturityAccrualCompounding().orElse(defaultCouponBasis.getCompounding()));

            InterestRateBasis couponBasis = new InterestRateBasis(dayCount, accrualCompounding, accrualFrequency);
            FixedRate accrualRate = new FixedRate(annualRate, couponBasis);
            PriceConvention priceConvention = getPriceConvention().orElse(market.getDefaultPriceConvention());

            DateAdjustment dateAdjustment = getDateAdjustment().orElse(market.getDefaultDateAdjustment());

            return new InterestAtMaturityBond(market, firstSettleDate, maturityDate, accrualRate, originalNotional,
                    calendar, dateAdjustment, yieldBasis, offeringYield, offeringPrice, priceConvention);
        }
    }
}
