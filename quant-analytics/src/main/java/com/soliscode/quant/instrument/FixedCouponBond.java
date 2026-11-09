package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.convention.YieldConvention;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.spec.BondSpecs;
import com.soliscode.quant.instrument.spec.DefaultFixedCouponBondSpec;
import com.soliscode.quant.instrument.spec.FixedCouponBondSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.WithOptionsBuilder;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodicSchedule;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.Schedule;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.calendar.Calendar;

import one.util.streamex.StreamEx;

///
/// Models a bond that pays coupons periodically based upon a fixed interest rate. This is the base class
/// for market specific fixed coupon bond classes. It can be instantiated directly in cases where a
/// market specific implementation is not required or where the bond characteristics are entirely data-driven.
///
/// # Construction
/// When instantiating a `FixedCouponBond`, the builder class {@link FixedCouponBond.Builder} should
/// be used in preference to the fields constructor. The starting point for building an instance is the
/// {@link FixedCouponBond#builder()} method.
///  ```java
///  FixedCouponBond bond = GenericFixedCouponBond.builder()
///       .setMaturityDate(maturityDate)
///       .setAnnualRate(0.05)
///       .build();
/// ```
/// In the example above, only two of the fields are being set, the rest are using default values. Some of the values
/// will be taken from the market if they have not been set explicitly. The table below lists the required and optional
/// fields and their default values. In cases where the value is taken from the market, the value for the default
/// market is listed in parenthesis.
///
/// | Field                     | Required | Default Value                                |
/// | :------------------------ | :------- | :------------------------------------------- |
/// | Maturity Date             | Yes      | None                                         |
/// | Coupon Rate               | Yes      | None                                         |
/// | Market                    | No       | [com.soliscode.quant.market.Markets#defaultBondMarket()] |
/// | Settlement Date Offset    | No       | From Market (1)                              |
/// | Calendar                  | No       | From Market (Weekends Only)                  |
/// | YieldBasis                | No       | From Market (Semiannual, Actual/Actual)      |
/// | Price Convention          | No       | From Market (Clean Price)                    |
/// | Date Adjustment           | No       | From Market (No Adjustment)                  |
/// | Roll Convention           | No       | From Market (End of Month)                   |
/// | Option Convention         | No       | From Market (All Optimal)                    |
/// | First Settle Date         | No       | `LocalDate.now()`                            |
/// | Original Notional         | No       | 100.0                                        |
/// | Offering Yield            | No       | Same as Coupon Rate                          |
/// | Offering Price            | No       | Same as Original Notional                    |
/// | First Regular Coupon Date | No       | None                                         |
/// | Last Regular Coupon Date  | No       | None                                         |
///
/// # Mutability
/// FixedCouponBond is an immutable class, and as such has no set methods. Modification is accomplished by making
/// a modified copy of the bond using the builder class. For example, to change the maturity date of the bond,
/// the builder can be initialized using the instance of the bond using the method
/// {@link FixedCouponBond#builder(FixedCouponBond)}:
/// ```java
///      FixedCouponBond originalBond = ...
///      FixedCouponBond modifiedBond = GenericFixedCouponBond.builder(originalBond)
///          .setMaturityDate(LocalDate.of(2023,7,1))
///          .build();
/// ```
/// A common case for modifying a bond is to use a different option convention. In this case a convenience method
/// has been provided: {@link FixedCouponBond#withOptionConvention(OptionConvention)}.
/// ```java
///      FixedCouponBond originalBond = ...
///      FixedCouponBond modifiedBond = originalBond.withOptionConvention(OptionConventions.FIRST_CALL);
/// ```
/// # Market Scenarios
/// Fixed coupon bonds do not have any uncertain cashflows, so in most cases no market scenario will be necessary
/// to generate them. Market scenarios may be required if:
/// - The bond contains embedded options that required market scenarios for analysis.
/// - The valuation methodology requires market scenarios and they are not provided as explicit arguments.
///
/// @author evanbergstrom
/// @since 1.0.0
///
public class FixedCouponBond extends AbstractCouponBond implements FixedRateBond  {

    private final CashflowSchedule cashflows;
    private final FixedRate couponRate;
    private final List<EmbeddedOption> options;
    private final OptionConvention optionConvention;

    /**
     * Fields constructor for a {@code FixedCouponBond}.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is made.
     * @param calendar              Calendar used to define the business days for the market. Coupons and principal
     *                              are paid on its business days, or on those of the market's payment calendar
     *                              ({@link BondMarket#getDefaultPaymentCalendar()}) if it is the market's default
     *                              calendar.
     * @param yieldBasis            Basis used for computing the yield.
     * @param originalNotional      The original notional amount for the bond.
     * @param offeringYield         Yield of the bond based upon it's offering price.
     * @param offeringPrice         Price at offering.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @param dateAdjustment        The date adjustment methodology used to move settlement to a business day.
     * @param rollConvention        The convention used to determine coupon dates that occur at the end of the month.
     * @param firstRegularDate      The first regular coupon date after an irregular first period.
     * @param lastRegularDate       The last regular coupon date before an irregular last period.
     * @param optionsArg            The embedded options for the bond.
     * @param optionConventionArg   The convention used to determine how to handle embedded options during calculation.
     * @param couponRateArg         The rate used to calculate the coupon payments.
     */
    public FixedCouponBond(final BondMarket market, final LocalDate firstSettleDate,
                           final LocalDate maturityDate, final Calendar calendar, final InterestRateBasis yieldBasis,
                           final double originalNotional, final DateAdjustment dateAdjustment,
                           final FixedRate couponRateArg,
                           final RollConvention rollConvention, final Optional<LocalDate> firstRegularDate,
                           final Optional<LocalDate> lastRegularDate, final double offeringYield,
                           final double offeringPrice, final PriceConvention priceConvention,
                           final List<EmbeddedOption> optionsArg,
                           final OptionConvention optionConventionArg) {
        super(market, firstSettleDate, maturityDate, calendar, yieldBasis, originalNotional,
                dateAdjustment, rollConvention, firstRegularDate, lastRegularDate, offeringYield,
                offeringPrice, priceConvention);
        Preconditions.notNull(couponRateArg, optionsArg, optionConventionArg);
        this.couponRate = couponRateArg;
        this.options = optionsArg;
        this.optionConvention = optionConventionArg;

        // The coupons accrue between unadjusted dates and are paid on business days, and so is the principal
        // (31 CFR 356.30(a)). A bond on its market's calendar pays by the market's payment calendar.
        Calendar paymentCalendar = calendar.equals(market.getDefaultCalendar())
                ? market.getDefaultPaymentCalendar() : calendar;
        Schedule schedule = PeriodicSchedule.builder()
                .setEffectiveDate(firstSettleDate)
                .setTerminationDate(maturityDate)
                .setPeriod(couponRateArg.getBasis().getFrequency())
                .setCalendar(paymentCalendar)
                .setDateAdjustment(dateAdjustment)
                .setRollConvention(rollConvention)
                .setFirstRegularDate(firstRegularDate)
                .setLastRegularDate(lastRegularDate)
                .build();
        LocalDate principalDate = schedule.getPeriods().getLast().getAdjustedEndDate();

        List<Cashflow> unmodifiableCashflows = StreamEx.of(schedule.getPeriods())
                .map(period -> (Cashflow) new FixedCoupon(couponRateArg, period))
                .append(new FullPrincipalPayment(principalDate))
                .collect(Collectors.toList());

        this.cashflows = CashflowSchedule.of(unmodifiableCashflows, originalNotional);    }

    /**
     * This constructor is used to quickly create a copy of the bond with an overridden option convention.
     *
     * @param bond          The bond to copy.
     * @param convention    The option convention to use.
     */
    protected FixedCouponBond(final FixedCouponBond bond, final OptionConvention convention) {
        super(bond);
        Preconditions.notNull(convention);
        this.couponRate = bond.couponRate;
        this.options = bond.options;
        this.optionConvention = convention;
        this.cashflows = bond.cashflows;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FixedCouponBond withOptionConvention(final OptionConvention convention) {
        return new FixedCouponBond(this, convention);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double presentValueFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<YieldConvention> convention = MarketYields.conventionOf(this);
        if (convention.isPresent()) {
            return MarketYields.presentValue(this, formula(convention.get(), quote.getTradeDate(),
                    quote.getSettleDate()), quote.getValue());
        }
        return CashflowYieldCalculations.presentValueFromYield(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), getYieldBasis(), options, optionConvention, scenario);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public final double priceFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<YieldConvention> convention = MarketYields.conventionOf(this);
        if (convention.isPresent()) {
            return MarketYields.price(this, formula(convention.get(), quote.getTradeDate(), quote.getSettleDate()),
                    quote.getValue());
        }
        return CashflowYieldCalculations.priceFromYield(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), getYieldBasis(), options, optionConvention, getPriceConvention(), scenario);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final YieldAnalysis priceAnalysisFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<YieldConvention> convention = MarketYields.conventionOf(this);
        if (convention.isPresent()) {
            return MarketYields.analysis(this, formula(convention.get(), quote.getTradeDate(),
                    quote.getSettleDate()), quote.getValue(), quote.getSettleDate());
        }
        return CashflowYieldCalculations.priceAnalysisFromYield(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), getYieldBasis(), options, optionConvention, getPriceConvention(), scenario);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------


    /**
     * {@inheritDoc}
     */
    @Override
    public final double yieldFromPrice(final PriceQuote quote, final Scenario scenario) {
        final Optional<YieldConvention> convention = MarketYields.conventionOf(this);
        if (convention.isPresent()) {
            return MarketYields.yieldFromPrice(this, formula(convention.get(), quote.getTradeDate(),
                    quote.getSettleDate()), quote.getValue());
        }
        return CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), getYieldBasis(), options, optionConvention, getPriceConvention(), scenario,
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        final Optional<YieldConvention> convention = MarketYields.conventionOf(this);
        if (convention.isPresent()) {
            final MarketYields.Formula formula = formula(convention.get(), quote.getTradeDate(),
                    quote.getSettleDate());
            return MarketYields.analysis(this, formula, MarketYields.yieldFromPrice(this, formula, quote.getValue()),
                    quote.getSettleDate());
        }
        return CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), getYieldBasis(), options, optionConvention, getPriceConvention(), scenario,
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accrued Interest
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public final double accruedInterest(final LocalDate settleDate, final Scenario scenario) {
        final Optional<YieldConvention> convention = MarketYields.conventionOf(this);
        if (convention.isPresent() && settleDate.isBefore(getMaturityDate())
                && !settleDate.isBefore(getFirstSettleDate())) {
            return MarketYields.accrued(this, formula(convention.get(), settleDate, settleDate));
        }
        return CashflowCalculations.accruedFixedInterest(cashflows, settleDate);
    }

    /// The bond's prices by its market's convention (F-006).
    private MarketYields.Formula formula(final YieldConvention convention, final LocalDate tradeDate,
            final LocalDate settleDate) {
        return MarketYields.coupon(this, convention, MarketYields.couponTerms(this), tradeDate, settleDate);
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
        return options;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OptionConvention getOptionConvention() {
        return optionConvention;
    }

    /**
     * Returns the rate used to calculate the coupon payments.
     *
     * @return the coupon rate.
     */
    public FixedRate getCouponRate() {
        return couponRate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public InterestRateBasis getCouponBasis() {
        return couponRate.getBasis();
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Builder
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Creates a new builder for {@code FixedCouponBond}. This method is equivalent to calling:
     * ```java
     *     new GenericFixedCouponBond.Builder();
     * ```
     *
     * @return An instance of the builder.
     */
    public static Builder builder() {
        return new FixedCouponBond.Builder(BondSpecs.DEFAULT_FIXED_COUPON_BOND);
    }

    /**
     * Creates a new builder for {@code FixedCouponBond} initialized with the values of another instance of the builder.
     * This method is equivalent to calling:
     * ```java
     *     new GenericFixedCouponBond.Builder(builder);
     * ```
     *
     * @param other the other builder to use to initialize this builder.
     * @return An instance of the builder.
     */
    public static Builder builder(final Builder other) {
        return new FixedCouponBond.Builder(other);
    }

    /**
     * Creates a new builder for {@code FixedCouponBond} initialized with the values of another instance of a bond.
     * This method is equivalent to calling:
     * ```java
     *     new GenericFixedCouponBond.Builder(bond);
     * ```
     *
     * @param bond the bond to use to initialize the builder.
     * @return An instance of the builder.
     */
    public static Builder builder(final FixedCouponBond bond) {
        return new FixedCouponBond.Builder(bond);
    }

    /**
     * A builder for {@code FixedCouponBond}.
     */
    public static class Builder
            extends AbstractCouponBond.Builder<Builder, FixedCouponBond>
            implements WithOptionsBuilder<Builder, FixedCouponBond> {

        private Optional<Double> annualRateOption = Optional.empty();
        private List<EmbeddedOption> options = new ArrayList<>();
        private Optional<OptionConvention> optionConventionOption = Optional.empty();
        private FixedCouponBondSpec spec = DefaultFixedCouponBondSpec.getInstance();

        /**
         * Creates a builder that takes its default values from a specification.
         *
         * @param specArg The specification that sets the defaults and builds the bond.
         */
        public Builder(final FixedCouponBondSpec specArg) {
            setSpec(specArg);
        }

        /**
         * Copy constructor for the builder.
         *
         * @param other The builder to copy.
         * @throws NullPointerException if the {@code other} argument is null.
         */
        public Builder(final Builder other) {
            super(other);
            this.spec = other.spec;
            this.annualRateOption = other.annualRateOption;
            this.options = new ArrayList<>(other.options);
            this.optionConventionOption = other.optionConventionOption;
        }

        /**
         * Constructor to initialize a builder from an already built object. This can be used to copy
         * the otherwise immutable object with modifications.
         *
         * @param bond the bond to initialize the builder with.
         */
        public Builder(final FixedCouponBond bond) {
            super(bond);
            this.spec = BondSpecs.DEFAULT_FIXED_COUPON_BOND;
            this.annualRateOption = Optional.of(bond.getCouponRate().getAnnualRate());
            this.options = new ArrayList<>(bond.getOptions());
            this.optionConventionOption = Optional.of(bond.getOptionConvention());
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder copy() {
            return new Builder(this);
        }

        /**
         * Set the specification used to determine the default values and how to build the bond.
         * @param specArg the specification.
         * @return An instance of the builder.
         */
        public Builder setSpec(final FixedCouponBondSpec specArg) {
            this.spec = specArg;
            this.spec.setDefaults(this);
            return this;
        }

        @Override
        public Builder setMarket(final BondMarket market) {
            super.setMarket(market);
            setCouponRateBasis(market.getDefaultCouponRateBasis());
            return self();
        }

        /**
         * Sets the coupon rate for the bond, using the annual rate of the given fixed rate.
         *
         * @param couponRate The coupon rate.
         * @return An instance of the builder.
         */
        public final Builder setCouponRate(final FixedRate couponRate) {
            this.annualRateOption = Optional.of(couponRate.getAnnualRate());
            return self();
        }

        /**
         * Sets the annual coupon rate for the bond.
         *
         * @param annualRate The annual coupon rate.
         * @return An instance of the builder.
         */
        public final Builder setAnnualRate(final double annualRate) {
            this.annualRateOption = Optional.of(annualRate);
            return self();
        }

        /**
         * Returns the annual coupon rate, if it has been set.
         *
         * @return The annual coupon rate, or an empty optional if it has not been set.
         */
        public Optional<Double> getAnnualRate() {
            return annualRateOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder addOption(final EmbeddedOption option) {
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
        public final Builder setOptionConvention(final OptionConvention strategy) {
            this.optionConventionOption = Optional.of(strategy);
            return self();

        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<OptionConvention> getOptionConvention() {
            return optionConventionOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public FixedCouponBond build() {
            return spec.build(this);
        }
    }
}
