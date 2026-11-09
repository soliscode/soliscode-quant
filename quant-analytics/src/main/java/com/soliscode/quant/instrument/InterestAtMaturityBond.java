package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.calc.InterestAtMaturityBondYieldCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * A bond that does not pay any coupons, and pays back the original principal and interest at the maturity date.
 * It differs from a zero coupon bond in that it is not sold at a discount, it is sold close to face value and
 * pays an additional amount of interest above the original face value at maturity.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class InterestAtMaturityBond extends AbstractBond implements FixedRateBond {

    /** The rate of interest accrual for the bond. */
    private final FixedRate accrualRate;

    /** The cashflows paid to the holder of the bond over it's lifetime. */
    private final CashflowSchedule cashflows;

    /**
     * The field constructor for the bond. This constructor should not be called directly,
     * and the {@link Builder} class should be used instead.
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
        super(market, firstSettleDate, maturityDate, calendar, yieldBasis, notional,
                offeringYield, offeringPrice, priceConvention);

        List<Cashflow> listOfCashflows = List.of(
                new FixedCoupon(accrualRateArg, firstSettleDate, maturityDate),
                new FullPrincipalPayment(maturityDate)
            );

        this.accrualRate = accrualRateArg;
        this.cashflows = CashflowSchedule.of(listOfCashflows, getOriginalNotional());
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

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public final double presentValueFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.presentValue(this, formula.get(), quote.getValue());
        }
        return InterestAtMaturityBondYieldCalculations.presentValueFromYield(quote.getSettleDate(), quote.getValue(),
                getFirstSettleDate(), getMaturityDate(), accrualRate, getYieldBasis(), getOriginalNotional());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double priceFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.price(this, formula.get(), quote.getValue());
        }
        return InterestAtMaturityBondYieldCalculations.priceFromYield(quote.getSettleDate(), quote.getValue(),
                getFirstSettleDate(), getMaturityDate(), accrualRate, getYieldBasis(), getOriginalNotional(),
                getPriceConvention());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldAnalysis priceAnalysisFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.analysis(this, formula.get(), quote.getValue(), quote.getSettleDate());
        }
        return InterestAtMaturityBondYieldCalculations.priceFromYieldAnalysis(quote.getSettleDate(), quote.getValue(),
                getFirstSettleDate(), getMaturityDate(), accrualRate, getYieldBasis(), getOriginalNotional(),
                getPriceConvention());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double yieldFromPrice(final PriceQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.yieldFromPrice(this, formula.get(), quote.getValue());
        }
        return InterestAtMaturityBondYieldCalculations.yieldFromPrice(quote.getSettleDate(), quote.getValue(),
                getFirstSettleDate(), getMaturityDate(), accrualRate, getYieldBasis(), getOriginalNotional(),
                getPriceConvention());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.analysis(this, formula.get(),
                    MarketYields.yieldFromPrice(this, formula.get(), quote.getValue()), quote.getSettleDate());
        }
        return InterestAtMaturityBondYieldCalculations.yieldFromPriceAnalysis(quote.getSettleDate(), quote.getValue(),
                getFirstSettleDate(), getMaturityDate(), accrualRate, getYieldBasis(), getOriginalNotional(),
                getPriceConvention());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accrued Interest
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public double accruedInterest(final LocalDate settleDate, final Scenario scenario) {
        if (settleDate.isBefore(getMaturityDate()) && !settleDate.isBefore(getFirstSettleDate())) {
            final Optional<MarketYields.Formula> formula = formula(settleDate);
            if (formula.isPresent()) {
                return MarketYields.accrued(this, formula.get());
            }
        }
        return InterestAtMaturityBondYieldCalculations.accruedInterest(accrualRate, getOriginalNotional(),
            getFirstSettleDate(), settleDate);
    }

    /// The bond's prices by its market's convention (F-006 R-19): MSRB Rule G-33(b)(i)(A) on the issuer's basis.
    private Optional<MarketYields.Formula> formula(final LocalDate settleDate) {
        return MarketYields.conventionOf(this)
                .map(convention -> MarketYields.interestAtMaturity(this, accrualRate, settleDate));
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

            LocalDate firstSettleDate = getFirstSettleDate().orElse(LocalDate.now(ZoneId.systemDefault()));
            LocalDate maturityDate = getMaturityDate().orElseThrow(() ->
                new IncompleteBuilderException("Missing maturity date"));

            double originalNotional = getOriginalNotional().orElse(DEFAULT_ORIGINAL_NOTIONAL);

            Calendar calendar = getHolidayCalendar().orElse(market.getDefaultCalendar());
            double offeringYield = getOfferingYield().orElseThrow(() ->
                new IncompleteBuilderException("Missing offering yield"));

            double offeringPrice = getOfferingYield().orElse(originalNotional);

            InterestRateBasis defaultYieldBasis = market.getDefaultYieldBasis();
            DayCount yieldDayCount = getYieldDayCount().orElse(defaultYieldBasis.getDayCount());
            Frequency yieldFrequency = getYieldFrequency().orElse(defaultYieldBasis.getFrequency());
            Compounding yieldCompounding = getYieldCompounding().orElse(defaultYieldBasis.getCompounding());
            InterestRateBasis yieldBasis = new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency);

            InterestRateBasis defaultCouponBasis = market.getDefaultCouponRateBasis();
            double annualRate = getAnnualRate().orElseThrow(() ->
                new IncompleteBuilderException("Missing accrual rate"));

            DayCount dayCount = getDayCount().orElse(defaultCouponBasis.getDayCount());
            Frequency accrualFrequency = getAccrualFrequency().orElse(defaultCouponBasis.getFrequency());
            Compounding accrualCompounding = getCompounding().orElse(defaultCouponBasis.getCompounding());

            InterestRateBasis couponBasis = new InterestRateBasis(dayCount, accrualCompounding, accrualFrequency);
            FixedRate accrualRate = new FixedRate(annualRate, couponBasis);
            PriceConvention priceConvention = getPriceConvention().orElse(market.getDefaultPriceConvention());

            return new InterestAtMaturityBond(market, firstSettleDate, maturityDate, accrualRate, originalNotional,
                    calendar, yieldBasis, offeringYield, offeringPrice, priceConvention);
        }
    }
}
