package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.DiscountBondYieldCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.convention.CouponTerms;
import com.soliscode.quant.cashflows.CashflowSchedule;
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
import com.soliscode.quant.option.WithOptionsBuilder;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * A bond that does not pay interest to the holder and is sold at a discount to face value.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ZeroCouponBond extends AbstractBond implements FixedRateBond {

    private final CashflowSchedule cashflows;
    private final List<EmbeddedOption> options;
    private final OptionConvention optionConvention;

    /**
     * Fields constructor for {@code ZeroCouponBond} objects. This is to be called by subclasses. To construct a zero
     * coupon bond, use the builder {@code ZeroCouponBond.BuilderBase}.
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
        super(market, firstSettleDate, maturityDate, calendar, yieldBasis, originalNotional,
                offeringYield, offeringPrice, priceConvention);
        Preconditions.notNull(optionsArg, optionConventionArg);

        this.cashflows = CashflowSchedule.of(
            Collections.singletonList(new FullPrincipalPayment(maturityDate)), originalNotional
            );

        this.options = optionsArg;
        this.optionConvention = optionConventionArg;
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
        this.options = other.options;
        this.optionConvention = convention;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Bond withOptionConvention(final OptionConvention convention) {
        return new ZeroCouponBond(this, convention);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}.
     */
    @Override
    public final double presentValueFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getTradeDate(), quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.presentValue(this, formula.get(), quote.getValue());
        }
        return DiscountBondYieldCalculations.presentValueFromYield(getMaturityDate(), getOriginalNotional(),
                quote.getValue(),
                getYieldBasis(), quote.getSettleDate(), options, optionConvention);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}.
     */
    @Override
    public final double priceFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getTradeDate(), quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.price(this, formula.get(), quote.getValue());
        }
        return DiscountBondYieldCalculations.priceFromYield(getMaturityDate(), getOriginalNotional(), quote.getValue(),
                getYieldBasis(), quote.getSettleDate(), options, getOptionConvention());
    }

    /**
     * {@inheritDoc}.
     */
    @Override
    public final YieldAnalysis priceAnalysisFromYield(final YieldQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getTradeDate(), quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.analysis(this, formula.get(), quote.getValue(), quote.getSettleDate());
        }
        return DiscountBondYieldCalculations.priceFromYieldAnalysis(getMaturityDate(), getOriginalNotional(),
                quote.getValue(),
                getYieldBasis(), quote.getSettleDate(), options, getOptionConvention());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}.
     */
    @Override
    public final double yieldFromPrice(final PriceQuote quote, final Scenario scneario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getTradeDate(), quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.yieldFromPrice(this, formula.get(), quote.getValue());
        }
        return DiscountBondYieldCalculations.yieldFromPrice(getMaturityDate(), getOriginalNotional(), quote.getValue(),
                getYieldBasis(), quote.getSettleDate(), options, getOptionConvention(),
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
    }

    /**
     * {@inheritDoc}.
     */
    @Override
    public final YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        final Optional<MarketYields.Formula> formula = formula(quote.getTradeDate(), quote.getSettleDate());
        if (formula.isPresent()) {
            return MarketYields.analysis(this, formula.get(),
                    MarketYields.yieldFromPrice(this, formula.get(), quote.getValue()), quote.getSettleDate());
        }
        return DiscountBondYieldCalculations.yieldFromPriceAnalysis(getMaturityDate(), getOriginalNotional(),
                quote.getValue(),
                getYieldBasis(), quote.getSettleDate(), options, getOptionConvention(),
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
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

    /// The bond's prices by its market's convention (F-006): a Treasury bill's investment rate (R-15), or a zero on
    /// the semiannual grid of its convention (R-21), to the lower of call and maturity.
    private Optional<MarketYields.Formula> formula(final LocalDate tradeDate, final LocalDate settleDate) {
        return MarketYields.conventionOf(this).map(convention -> MarketYields.isBill(convention, this)
                ? MarketYields.bill(this, settleDate)
                : MarketYields.coupon(this, convention, CouponTerms.zeroCoupon(getFirstSettleDate(),
                        getMaturityDate()), tradeDate, settleDate));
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
        extends Bond.Builder<B, I>, WithOptionsBuilder<B, I> {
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
            this.options = new ArrayList<>(bond.getOptions());
            this.optionConventionOption = Optional.of(bond.getOptionConvention());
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

            LocalDate firstSettleDate = getFirstSettleDate().orElse(LocalDate.now(ZoneId.systemDefault()));
            LocalDate maturityDate = getMaturityDate().orElseThrow(()
                    -> new IncompleteBuilderException("Missing maturity date"));

            double originalNotional = getOriginalNotional().orElse(DEFAULT_ORIGINAL_NOTIONAL);

            InterestRateBasis defaultYieldBasis = market.getDefaultYieldBasis();
            DayCount yieldDayCount = getYieldDayCount().orElse(defaultYieldBasis.getDayCount());
            Frequency yieldFrequency = getYieldFrequency().orElse(defaultYieldBasis.getFrequency());
            Compounding yieldCompounding = getYieldCompounding().orElse(defaultYieldBasis.getCompounding());
            InterestRateBasis yieldBasis = new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency);

            Calendar calendar = getHolidayCalendar().orElse(market.getDefaultCalendar());
            double offeringYield = getOfferingYield().orElseThrow(()
                    -> new IncompleteBuilderException("Missing offering yield"));

            double offeringPrice = getOfferingPrice().orElse(originalNotional);

            OptionConvention optionConvention = getOptionConvention().orElse(OptionConventions.ALL_OPTIMAL);
            PriceConvention priceConvention = getPriceConvention().orElse(market.getDefaultPriceConvention());

            List<EmbeddedOption> optionList = Collections.unmodifiableList(getOptions());

            return new ZeroCouponBond(market, firstSettleDate, maturityDate, calendar, yieldBasis, originalNotional,
                    offeringYield, offeringPrice, priceConvention, optionList, optionConvention);
        }
    }
}
