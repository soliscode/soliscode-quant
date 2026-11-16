package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.spec.BondSpecs;
import com.soliscode.quant.instrument.spec.DefaultFixedCouponBondSpec;
import com.soliscode.quant.instrument.spec.FixedCouponBondSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.WithOptionsBuilder;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodicSchedule;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCount;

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
/// | First Settle Date         | Yes      | None                                         |
/// | Market                    | No       | [com.soliscode.quant.market.Markets#defaultBondMarket()] |
/// | Settlement Date Offset    | No       | From Market (1)                              |
/// | Calendar                  | No       | From Market (Weekends Only)                  |
/// | YieldBasis                | No       | From Market (Semiannual, Actual/Actual)      |
/// | Price Convention          | No       | From Market (Clean Price)                    |
/// | Date Adjustment           | No       | From Market (No Adjustment)                  |
/// | Roll Convention           | No       | From Market (End of Month)                   |
/// | Option Convention         | No       | From Market (All Optimal)                    |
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

    /** The roll day of a schedule whose coupon dates all fall on month ends. */
    private static final int MONTH_END_ROLL_DAY = 31;

    /** The months in a year, the longest coupon period that can be measured in coupon periods. */
    private static final int MONTHS_IN_YEAR = 12;

    private final CashflowSchedule cashflows;
    private final FixedRate couponRate;
    private final List<EmbeddedOption> options;
    /**
     * The options as the caller gave them, before the market's days of notice after trade, which a copy of the bond
     * starts from.
     */
    private final List<EmbeddedOption> givenOptions;
    private final OptionConvention optionConvention;
    private final boolean yieldBasisGiven;
    private final boolean couponDayCountGiven;

    /**
     * Fields constructor for a {@code FixedCouponBond} whose yield basis and coupon day count are given: the yield
     * basis is used as given, and the coupon day count is the inner day count of its coupon periods. The coupons,
     * their accrual and the options' days of notice after trade follow the market's convention
     * ({@link BondMarket#getMarketConvention()}), as for the bonds the builder builds.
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
        this(market, firstSettleDate, maturityDate, calendar, Optional.of(yieldBasis), originalNotional,
                dateAdjustment, couponRateArg, rollConvention, firstRegularDate, lastRegularDate, offeringYield,
                offeringPrice, priceConvention, optionsArg, optionConventionArg, true);
    }

    /**
     * Fields constructor for a {@code FixedCouponBond} that takes its market's convention
     * ({@link BondMarket#getMarketConvention()}) when it is built (F-006 design sections 3.1 to 3.5 and 4).
     * <p>
     * With the discount time in coupon periods ({@link MarketConvention.DiscountTime#COUPON_PERIODS}), a bond with no
     * yield basis given takes as its yield basis its schedule's coupon-period day count
     * ({@link PeriodicSchedule#couponPeriodDayCount}), at its coupon frequency (requirements R-09), with the market's
     * yield compounding and, if the convention has one, a final-period basis of the convention's final-period
     * compounding on that day count and frequency. The inner day count of the coupon periods is the coupon day count,
     * or, for a bond paying on month ends whose coupon day count is not given, the market's month-end day count
     * where it has one (requirements R-07). Its coupons pay by {@link FixedCoupon.AmountRule#COUPON_PERIODS}. With
     * the discount time as the yield basis's year fraction, the default, a bond with no yield basis given takes the
     * market's default yield basis, and its coupons pay by {@link FixedCoupon.AmountRule#DAY_COUNT}, as before F-006.
     * <p>
     * Whatever the discount time, the coupons accrue by the convention's accrual
     * ({@link MarketConvention#getAccrual()}). A coupon day count the caller set ({@code couponDayCountGivenArg})
     * counts the coupons' amounts, by {@link FixedCoupon.AmountRule#DAY_COUNT} against their reference periods
     * (ICMA Rule 251.1), and their accrual, whatever the convention's accrual and discount time (F-006 design
     * section 10.2); the discount time is the convention's. A schedule whose period is not a whole number of months
     * from 1 to 12, such as a weekly or daily one, cannot be measured in coupon periods: where the convention asks
     * for coupon periods or the fraction of the coupon period, the bond takes the year-fraction path, the market's
     * default yield basis (or the one given) with no final-period basis, {@link FixedCoupon.AmountRule#DAY_COUNT},
     * and accrual by the coupon day count, or by the convention's under
     * {@link MarketConvention.Accrual#ACCRUAL_DAY_COUNT} (design section 10.3).
     * <p>
     * The principal carries its scheduled date beside its payment date, and
     * every option whose style was given no days of notice after trade takes the convention's
     * ({@link EmbeddedOption#withMarketNoticeAfterTradeDays(int)}; F-006 design section 10.5). A yield basis
     * given is used as given, with the final-period basis it holds, if any.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is made.
     * @param calendar              Calendar used to define the business days for the market, as for the other
     *                              constructor.
     * @param yieldBasis            Basis used for computing the yield, or empty to take it from the market's
     *                              convention.
     * @param originalNotional      The original notional amount for the bond.
     * @param dateAdjustment        The date adjustment methodology used to move settlement to a business day.
     * @param couponRateArg         The rate used to calculate the coupon payments.
     * @param rollConvention        The convention used to determine coupon dates that occur at the end of the month.
     * @param firstRegularDate      The first regular coupon date after an irregular first period.
     * @param lastRegularDate       The last regular coupon date before an irregular last period.
     * @param offeringYield         Yield of the bond based upon it's offering price.
     * @param offeringPrice         Price at offering.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @param optionsArg            The embedded options for the bond.
     * @param optionConventionArg   The convention used to determine how to handle embedded options during calculation.
     * @param couponDayCountGivenArg {@code true} if the coupon rate's day count is the caller's, which is then the
     *                              inner day count whatever the dates and counts the coupons' amounts and
     *                              accrual; {@code false} if it is the market's.
     * @throws NullPointerException if an argument is {@code null}.
     * @throws IllegalArgumentException if the coupon day count cannot measure a coupon's period, such as
     *                              Actual/Actual (ICMA) a period shorter than half a month.
     */
    public FixedCouponBond(final BondMarket market, final LocalDate firstSettleDate,
                           final LocalDate maturityDate, final Calendar calendar,
                           final Optional<InterestRateBasis> yieldBasis,
                           final double originalNotional, final DateAdjustment dateAdjustment,
                           final FixedRate couponRateArg,
                           final RollConvention rollConvention, final Optional<LocalDate> firstRegularDate,
                           final Optional<LocalDate> lastRegularDate, final double offeringYield,
                           final double offeringPrice, final PriceConvention priceConvention,
                           final List<EmbeddedOption> optionsArg,
                           final OptionConvention optionConventionArg, final boolean couponDayCountGivenArg) {
        this(market, firstSettleDate, maturityDate, calendar, originalNotional, dateAdjustment, rollConvention,
                firstRegularDate, lastRegularDate, offeringYield, offeringPrice, priceConvention, optionConventionArg,
                terms(market, firstSettleDate, maturityDate, calendar, yieldBasis, dateAdjustment, couponRateArg,
                        rollConvention, firstRegularDate, lastRegularDate, optionsArg, couponDayCountGivenArg));
    }

    private FixedCouponBond(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
                            final Calendar calendar, final double originalNotional,
                            final DateAdjustment dateAdjustment, final RollConvention rollConvention,
                            final Optional<LocalDate> firstRegularDate, final Optional<LocalDate> lastRegularDate,
                            final double offeringYield, final double offeringPrice,
                            final PriceConvention priceConvention, final OptionConvention optionConventionArg,
                            final Terms terms) {
        super(market, firstSettleDate, maturityDate, calendar, terms.yieldBasis(), originalNotional,
                dateAdjustment, rollConvention, firstRegularDate, lastRegularDate, offeringYield,
                offeringPrice, priceConvention);
        Preconditions.notNull(optionConventionArg);
        this.couponRate = terms.couponRate();
        this.options = terms.options();
        this.givenOptions = terms.givenOptions();
        this.optionConvention = optionConventionArg;
        this.cashflows = CashflowSchedule.of(terms.cashflows(), originalNotional);
        this.yieldBasisGiven = terms.yieldBasisGiven();
        this.couponDayCountGiven = terms.couponDayCountGiven();
    }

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
        this.givenOptions = bond.givenOptions;
        this.optionConvention = convention;
        this.cashflows = bond.cashflows;
        this.yieldBasisGiven = bond.yieldBasisGiven;
        this.couponDayCountGiven = bond.couponDayCountGiven;
    }

    /** What a bond is built from its market's convention: its yield basis, cash flows and options. */
    private record Terms(InterestRateBasis yieldBasis, FixedRate couponRate, List<Cashflow> cashflows,
            List<EmbeddedOption> options, List<EmbeddedOption> givenOptions, boolean yieldBasisGiven,
            boolean couponDayCountGiven) {
    }

    // Each choice here is made from the market convention's parameters and the bond's own dates, when the bond is
    // built; the calculation that later uses the result does not know what kind of bond it is (F-006 design 3.1).
    private static Terms terms(final BondMarket market, final LocalDate firstSettleDate,
            final LocalDate maturityDate, final Calendar calendar, final Optional<InterestRateBasis> givenYieldBasis,
            final DateAdjustment dateAdjustment, final FixedRate couponRate, final RollConvention rollConvention,
            final Optional<LocalDate> firstRegularDate, final Optional<LocalDate> lastRegularDate,
            final List<EmbeddedOption> options, final boolean couponDayCountGiven) {
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(calendar, "calendar");
        Objects.requireNonNull(givenYieldBasis, "yieldBasis");
        Objects.requireNonNull(couponRate, "couponRate");
        Objects.requireNonNull(options, "options");
        final MarketConvention convention = market.getMarketConvention();

        // The coupons accrue between unadjusted dates and are paid on business days, and so is the principal
        // (31 CFR 356.30(a)). A bond on its market's calendar pays by the market's payment calendar.
        final Calendar paymentCalendar = calendar.equals(market.getDefaultCalendar())
                ? market.getDefaultPaymentCalendar() : calendar;
        final PeriodicSchedule schedule = PeriodicSchedule.builder()
                .setEffectiveDate(firstSettleDate)
                .setTerminationDate(maturityDate)
                .setPeriod(couponRate.getBasis().getFrequency())
                .setCalendar(paymentCalendar)
                .setDateAdjustment(dateAdjustment)
                .setRollConvention(rollConvention)
                .setFirstRegularDate(firstRegularDate)
                .setLastRegularDate(lastRegularDate)
                .build();

        // A schedule whose period is not 1 to 12 whole months, such as a weekly or daily one, cannot be measured in
        // coupon periods, so it takes the year-fraction path whatever the convention asks (F-006 design 10.3).
        final boolean wholeMonths = inWholeMonths(schedule.getPeriod());
        final boolean couponPeriods = wholeMonths
                && convention.getDiscountTime() == MarketConvention.DiscountTime.COUPON_PERIODS;
        final boolean periodFraction = wholeMonths
                && convention.getAccrual() == MarketConvention.Accrual.COUPON_PERIOD_FRACTION;
        final DayCount couponDayCount = couponRate.getBasis().getDayCount();
        final Optional<CouponPeriodDayCount> periodDayCount = couponPeriods || periodFraction
                ? Optional.of(couponPeriodDayCount(schedule, couponDayCount, convention, couponDayCountGiven))
                : Optional.empty();
        // A coupon day count the caller set counts the coupon's amount and accrual whatever the convention's accrual
        // and discount time (F-006 design 10.2, ICMA Rule 251.1); the discount time is the convention's.
        final Optional<DayCount> accrualDayCount = couponDayCountGiven ? Optional.of(couponDayCount)
                : switch (convention.getAccrual()) {
                    case COUPON_DAY_COUNT -> couponPeriods ? Optional.of(couponDayCount) : Optional.empty();
                    case COUPON_PERIOD_FRACTION -> periodDayCount.map(DayCount.class::cast);
                    case ACCRUAL_DAY_COUNT -> convention.getAccrualDayCount();
                };
        final FixedCoupon.AmountRule amountRule = couponPeriods && !couponDayCountGiven
                ? FixedCoupon.AmountRule.COUPON_PERIODS : FixedCoupon.AmountRule.DAY_COUNT;

        final List<SchedulePeriod> periods = schedule.getPeriods();
        final SchedulePeriod last = periods.getLast();
        final List<Cashflow> cashflows = Stream.concat(periods.stream()
                .map(period -> accrualDayCount
                        .map(dayCount -> (Cashflow) new FixedCoupon(couponRate, period, Optional.empty(), dayCount,
                                amountRule))
                        .orElseGet(() -> new FixedCoupon(couponRate, period))),
                Stream.of(new FullPrincipalPayment(last.getAdjustedEndDate(), last.getEndDate())))
                .toList();

        final InterestRateBasis yieldBasis = givenYieldBasis.orElseGet(() -> periodDayCount
                .filter(dayCount -> couponPeriods)
                .map(dayCount -> couponPeriodBasis(dayCount, market.getDefaultYieldBasis().getCompounding(),
                        couponRate.getBasis().getFrequency(), convention))
                .orElseGet(market::getDefaultYieldBasis));

        final int noticeAfterTradeDays = convention.getNoticeAfterTradeDays();
        final List<EmbeddedOption> withNotice = options.stream()
                .map(option -> withMarketNoticeAfterTrade(option, noticeAfterTradeDays))
                .toList();
        return new Terms(yieldBasis, couponRate, cashflows, withNotice, List.copyOf(options),
                givenYieldBasis.isPresent(), couponDayCountGiven);
    }

    // Whether a schedule's period is a whole number of months from 1 to 12, so that time can be measured in its coupon
    // periods (PeriodicSchedule#couponPeriodDayCount).
    private static boolean inWholeMonths(final Period period) {
        final long months = period.toTotalMonths();
        return months >= 1 && months <= MONTHS_IN_YEAR && period.get(ChronoUnit.DAYS) == 0;
    }

    // The schedule's coupon-period day count on the coupon day count; for a bond paying on month ends whose coupon
    // day count is the market's, on the market's month-end day count where it has one (F-006 design 3.1, R-07). A
    // short first period is measured as the convention's short-first-period rule says (design 3.1, R-03 and R-17).
    private static CouponPeriodDayCount couponPeriodDayCount(final PeriodicSchedule schedule,
            final DayCount couponDayCount, final MarketConvention convention, final boolean couponDayCountGiven) {
        final CouponPeriodDayCount periods = schedule.couponPeriodDayCount(couponDayCount,
                convention.getPeriodLength(), convention.getShortFirstPeriod());
        if (couponDayCountGiven || periods.getRollDay() != MONTH_END_ROLL_DAY) {
            return periods;
        }
        return convention.getMonthEndDayCount()
                .map(monthEnd -> schedule.couponPeriodDayCount(monthEnd, convention.getPeriodLength(),
                        convention.getShortFirstPeriod()))
                .orElse(periods);
    }

    // The yield basis on the coupon periods at the coupon frequency, with the final-period basis of the convention's
    // final-period compounding on the same day count and frequency, if it has one (F-006 design 3.2).
    private static InterestRateBasis couponPeriodBasis(final DayCount dayCount, final Compounding compounding,
            final Frequency frequency, final MarketConvention convention) {
        final @Nullable InterestRateBasis finalPeriod = convention.getFinalPeriodCompounding()
                .map(finalCompounding -> new InterestRateBasis(dayCount, finalCompounding, frequency))
                .orElse(null);
        return new InterestRateBasis(dayCount, compounding, frequency, finalPeriod);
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
     * <p>
     * Each cash flow is discounted to the date the market's convention gives (its scheduled or its payment date),
     * with the yield basis's final-period basis where settlement lies in a stream's final period.
     */
    @Override
    public double presentValueFromYield(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldCalculations.presentValueFromYield(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), yieldBasisOf(quote), options, optionConvention, scenario, discountTo());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public final double priceFromYield(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldCalculations.priceFromYield(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), yieldBasisOf(quote), options, optionConvention, getPriceConvention(), scenario,
                discountTo());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final YieldAnalysis priceAnalysisFromYield(final YieldQuote quote, final Scenario scenario) {
        return CashflowYieldCalculations.priceAnalysisFromYield(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), yieldBasisOf(quote), options, optionConvention, getPriceConvention(), scenario,
                discountTo());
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
    public final double yieldFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldFromPrice(quote, scenario, config))
                .orElseGet(() -> CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(),
                        quote.getSettleDate(), quote.getValue(), getYieldBasis(), options, optionConvention,
                        getPriceConvention(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final double yieldFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), getYieldBasis(), options, optionConvention, getPriceConvention(), scenario,
                solverConfig, discountTo());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final double yieldFromPrice(final PriceQuote quote, final InterestRateBasis basis,
            final Scenario scenario) {
        final InterestRateBasis given = Objects.requireNonNull(basis, "basis");
        return marketYieldSolverConfig()
                .map(config -> CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(),
                        quote.getSettleDate(), quote.getValue(), given, options, optionConvention,
                        getPriceConvention(), scenario, config, discountTo()))
                .orElseGet(() -> CashflowYieldCalculations.yieldFromPrice(cashflows, quote.getTradeDate(),
                        quote.getSettleDate(), quote.getValue(), given, options, optionConvention,
                        getPriceConvention(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     * The yield is solved, where it must be, with the market convention's solver configuration, and the closed-form
     * yield of one payment left is bounded by it; a convention that sets none solves with the default and bounds no
     * closed form (F-006 design 10.4).
     */
    @Override
    public final YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario) {
        return marketYieldSolverConfig()
                .map(config -> yieldAnalysisFromPrice(quote, scenario, config))
                .orElseGet(() -> CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, quote.getTradeDate(),
                        quote.getSettleDate(), quote.getValue(), getYieldBasis(), options, optionConvention,
                        getPriceConvention(), scenario, discountTo()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final YieldAnalysis yieldAnalysisFromPrice(final PriceQuote quote, final Scenario scenario,
            final SolverConfig solverConfig) {
        return CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, quote.getTradeDate(), quote.getSettleDate(),
                quote.getValue(), getYieldBasis(), options, optionConvention, getPriceConvention(), scenario,
                solverConfig, discountTo());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accrued Interest
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     */
    @Override
    public final double accruedInterest(final LocalDate settleDate, final Scenario scenario) {
        return CashflowCalculations.accruedFixedInterest(cashflows, settleDate);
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
            // The options as the caller gave them, so that the copy takes its market's days of notice after trade
            // when it is built.
            this.options = new ArrayList<>(bond.givenOptions);
            this.optionConventionOption = Optional.of(bond.getOptionConvention());
            // A part the bond took from its market's convention is the market's again, so that the copy takes it
            // from the convention when it is built.
            if (!bond.yieldBasisGiven) {
                setYieldBasisFromMarket(bond.getMarket().getDefaultYieldBasis());
            }
            if (!bond.couponDayCountGiven) {
                setCouponRateBasisFromMarket(bond.getCouponBasis());
            }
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
         * <p>
         * The bond also takes the market's default option convention ({@link BondMarket#getDefaultOptionConvention()},
         * F-006 design section 4), as it takes the market's bases; a convention set after the market is the bond's.
         * <p>
         * It resets the option convention and the roll convention: one set before it, or copied from a bond, is
         * replaced by the market's default. Set them after {@code setMarket} (the user's decision, #44; F-006 design
         * 10.6).
         */
        @Override
        public Builder setMarket(final BondMarket market) {
            super.setMarket(market);
            return setOptionConvention(market.getDefaultOptionConvention());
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
