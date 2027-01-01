/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionHostBuilder;
import com.soliscode.quant.option.WithOptionsBuilder;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodicSchedule;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;

/// The settings a bond is built from, shared by [BondTerms.Builder] and the builder of
/// `com.soliscode.quant.instrument.Bond` (F-002 design section 2.5). It is the base of those two, and not for a caller
/// to extend.
///
/// A new builder holds the values of [Markets#DEFAULT_BOND_MARKET], and [#setMarket(BondMarket)] puts another market's
/// in their place. What the caller sets afterwards wins.
///
/// What the bond pays follows from what is set:
/// - a coupon rate gives a coupon at a fixed rate each period;
/// - [#setInterestAtMaturity(double)] gives all the interest in one payment at the end;
/// - neither gives a bond with no coupon;
/// - [#setLeg(Leg)] gives a leg made by the caller, in place of all of these.
///
/// @param <B> the builder.
public abstract class BondSettings<B extends BondSettings<B>> implements WithOptionsBuilder<B>, OptionHostBuilder {

    private static final double DEFAULT_ORIGINAL_NOTIONAL = 100.0;

    private static final String MARKET = "market";
    private static final String START_DATE = "startDate";
    private static final String MATURITY_DATE = "maturityDate";
    private static final String ORIGINAL_NOTIONAL = "originalNotional";
    private static final String COUPON_RATE = "couponRate";
    private static final String COUPON_DAY_COUNT = "couponDayCount";
    private static final String COUPON_COMPOUNDING = "couponCompounding";
    private static final String COUPON_FREQUENCY = "couponFrequency";
    private static final String ACCRUAL_DAY_COUNT = "accrualDayCount";
    private static final String ROLL_CONVENTION = "rollConvention";
    private static final String FIRST_REGULAR_DATE = "firstRegularDate";
    private static final String LAST_REGULAR_DATE = "lastRegularDate";
    private static final String EX_COUPON = "exCoupon";
    private static final String INDEXATION = "indexation";
    private static final String INTEREST_AT_MATURITY = "interestAtMaturity";
    private static final String MATURITY_DAY_COUNT = "maturityInterestDayCount";
    private static final String MATURITY_FREQUENCY = "maturityInterestFrequency";
    private static final String MATURITY_COMPOUNDING = "maturityInterestCompounding";
    private static final String PRINCIPAL = "principal";
    private static final String DATE_ADJUSTMENT = "dateAdjustment";
    private static final String REDEMPTION_ADJUSTMENT = "redemptionAdjustment";
    private static final String PAYMENT_CALENDAR = "paymentCalendar";
    private static final String YIELD_BASIS = "yieldBasis";
    private static final String PRICE_CONVENTION = "priceConvention";
    private static final String QUOTATION = "quotation";
    private static final String HOLIDAY_CALENDAR = "holidayCalendar";
    private static final String SETTLEMENT_CALENDAR = "settlementCalendar";

    /// What only a coupon paid each period has.
    private static final Set<String> PERIODIC = Set.of(COUPON_DAY_COUNT, COUPON_COMPOUNDING, COUPON_FREQUENCY,
            ACCRUAL_DAY_COUNT, ROLL_CONVENTION, FIRST_REGULAR_DATE, LAST_REGULAR_DATE, EX_COUPON);

    /// What only interest paid at maturity has.
    private static final Set<String> AT_MATURITY = Set.of(MATURITY_DAY_COUNT, MATURITY_FREQUENCY,
            MATURITY_COMPOUNDING);

    /// What a leg given whole has already.
    private static final Set<String> OF_LEG = union(PERIODIC, AT_MATURITY, Set.of(START_DATE, MATURITY_DATE,
            ORIGINAL_NOTIONAL, COUPON_RATE, INTEREST_AT_MATURITY, PRINCIPAL, DATE_ADJUSTMENT,
            REDEMPTION_ADJUSTMENT, PAYMENT_CALENDAR, INDEXATION));

    /// What [#setMarket(BondMarket)] puts the market's own value in place of.
    private static final Set<String> RESET_BY_MARKET = Set.of(COUPON_DAY_COUNT, COUPON_COMPOUNDING, COUPON_FREQUENCY,
            ACCRUAL_DAY_COUNT, ROLL_CONVENTION, DATE_ADJUSTMENT, PAYMENT_CALENDAR, YIELD_BASIS, PRICE_CONVENTION,
            HOLIDAY_CALENDAR, SETTLEMENT_CALENDAR);

    /// The names of the settings the caller made.
    private final Set<String> given = new HashSet<>();

    private BondMarket market;
    private Calendar holidayCalendar;
    private @Nullable Calendar settlementCalendar;
    private @Nullable Calendar paymentCalendar;
    private @Nullable Leg leg;
    private @Nullable LocalDate startDate;
    private @Nullable LocalDate maturityDate;
    private double originalNotional = DEFAULT_ORIGINAL_NOTIONAL;
    private @Nullable Double couponRate;
    private InterestRateBasis couponBasis;
    private boolean couponDayCountGiven;
    private @Nullable DayCount accrualDayCount;
    private DateAdjustment dateAdjustment;
    private @Nullable DateAdjustment redemptionAdjustment;
    private RollConvention rollConvention;
    private Optional<LocalDate> firstRegularDate = Optional.empty();
    private Optional<LocalDate> lastRegularDate = Optional.empty();
    private Optional<ExCouponRule> exCoupon = Optional.empty();
    private Optional<IndexationTerms> indexation = Optional.empty();
    private @Nullable Double maturityRate;
    private @Nullable DayCount maturityDayCount;
    private @Nullable Frequency maturityFrequency;
    private @Nullable Compounding maturityCompounding;
    private PrincipalTerms principal = BulletPrincipal.AT_PAR;
    private InterestRateBasis yieldBasis;
    private boolean yieldBasisGiven;
    private PriceConvention priceConvention;
    private Quotation quotation = Quotations.NOMINAL;
    private @Nullable Double offeringPrice;
    private @Nullable Double offeringYield;
    private boolean offeringYieldFromInterest;
    private final List<EmbeddedOption> options;

    /// Makes settings that hold the values of [Markets#DEFAULT_BOND_MARKET].
    protected BondSettings() {
        this.market = Markets.DEFAULT_BOND_MARKET;
        this.holidayCalendar = market.getDefaultCalendar();
        this.couponBasis = market.getDefaultCouponRateBasis();
        this.dateAdjustment = market.getDefaultDateAdjustment();
        this.rollConvention = market.getDefaultRollConvention();
        this.yieldBasis = market.getDefaultYieldBasis();
        this.priceConvention = market.getDefaultPriceConvention();
        this.options = new ArrayList<>();
    }

    /// Makes a copy of settings, with what was given still marked so.
    ///
    /// @param other the settings to copy.
    /// @throws NullPointerException if `other` is `null`.
    protected BondSettings(final BondSettings<?> other) {
        Objects.requireNonNull(other, "other");
        this.given.addAll(other.given);
        this.market = other.market;
        this.holidayCalendar = other.holidayCalendar;
        this.settlementCalendar = other.settlementCalendar;
        this.paymentCalendar = other.paymentCalendar;
        this.leg = other.leg;
        this.startDate = other.startDate;
        this.maturityDate = other.maturityDate;
        this.originalNotional = other.originalNotional;
        this.couponRate = other.couponRate;
        this.couponBasis = other.couponBasis;
        this.couponDayCountGiven = other.couponDayCountGiven;
        this.accrualDayCount = other.accrualDayCount;
        this.dateAdjustment = other.dateAdjustment;
        this.redemptionAdjustment = other.redemptionAdjustment;
        this.rollConvention = other.rollConvention;
        this.firstRegularDate = other.firstRegularDate;
        this.lastRegularDate = other.lastRegularDate;
        this.exCoupon = other.exCoupon;
        this.indexation = other.indexation;
        this.maturityRate = other.maturityRate;
        this.maturityDayCount = other.maturityDayCount;
        this.maturityFrequency = other.maturityFrequency;
        this.maturityCompounding = other.maturityCompounding;
        this.principal = other.principal;
        this.yieldBasis = other.yieldBasis;
        this.yieldBasisGiven = other.yieldBasisGiven;
        this.priceConvention = other.priceConvention;
        this.quotation = other.quotation;
        this.offeringPrice = other.offeringPrice;
        this.offeringYield = other.offeringYield;
        this.offeringYieldFromInterest = other.offeringYieldFromInterest;
        this.options = new ArrayList<>(other.options);
    }

    private static Set<String> union(final Set<String> first, final Set<String> second, final Set<String> third) {
        final Set<String> all = new HashSet<>(first);
        all.addAll(second);
        all.addAll(third);
        return Set.copyOf(all);
    }

    private B given(final String... settings) {
        given.addAll(List.of(settings));
        return self();
    }

    /// Returns the names of the settings that the caller made, each its setter's name without `set`. One that
    /// [#setMarket(BondMarket)] or [#setHolidayCalendar(Calendar)] has reset since is not among them. A leg given
    /// whole counts as all of the settings that it takes the place of.
    ///
    /// @return the names, unmodifiable.
    protected final Set<String> getGivenSettings() {
        return leg != null ? union(given, OF_LEG, Set.of()) : Set.copyOf(given);
    }

    /// Counts every setting made so far as not the caller's, once a type has made them. A yield basis or a coupon day
    /// count still counts as given in place of the market's.
    ///
    /// @param timing when the type's bonds pay their interest.
    /// @throws IllegalArgumentException naming the settings that a bond of that timing does not have.
    protected final void clearGivenSettings(final CouponTiming timing) {
        checkSettings(timing);
        given.clear();
    }

    /// Refuses the settings made by the caller that only a bond which pays its interest at another time has.
    ///
    /// @param timing when the bond pays its interest.
    /// @throws IllegalArgumentException naming the settings that a bond of that timing does not have.
    protected final void checkSettings(final CouponTiming timing) {
        if (timing != CouponTiming.PERIODIC) {
            refuse(union(PERIODIC, Set.of(COUPON_RATE), Set.of()), "a type of bond with no periodic coupon");
        }
        if (timing != CouponTiming.AT_MATURITY) {
            refuse(union(AT_MATURITY, Set.of(INTEREST_AT_MATURITY), Set.of()),
                    "a type of bond with no interest at maturity");
        }
    }

    /// Sets the market the bond trades in, and puts the market's values in place of these settings, whoever made them:
    /// the yield basis, the price convention, the holiday, settlement and payment calendars, the date adjustment, the
    /// roll convention, and a periodic coupon's day count, compounding, frequency and accrual day count. Set your own
    /// after it. It leaves every other setting, the basis of interest at maturity among them.
    ///
    /// @param marketArg the market.
    /// @return this builder.
    /// @throws NullPointerException if the market is `null`.
    public B setMarket(final BondMarket marketArg) {
        this.market = Objects.requireNonNull(marketArg, MARKET);
        this.holidayCalendar = marketArg.getDefaultCalendar();
        this.settlementCalendar = null;
        this.paymentCalendar = null;
        this.couponBasis = marketArg.getDefaultCouponRateBasis();
        this.couponDayCountGiven = false;
        this.accrualDayCount = null;
        this.dateAdjustment = marketArg.getDefaultDateAdjustment();
        this.rollConvention = marketArg.getDefaultRollConvention();
        this.yieldBasis = marketArg.getDefaultYieldBasis();
        this.yieldBasisGiven = false;
        this.priceConvention = marketArg.getDefaultPriceConvention();
        given.removeAll(RESET_BY_MARKET);
        return given(MARKET);
    }

    /// Returns the market.
    ///
    /// @return the market, never empty.
    public Optional<BondMarket> getMarket() {
        return Optional.of(market);
    }

    /// Sets the calendar that settlement is counted on. Where it is not the market's own default, the payments move by
    /// it too, unless [#setPaymentCalendar(Calendar)] is called. A leg given whole keeps its own.
    ///
    /// @param calendar the calendar.
    /// @return this builder.
    public B setHolidayCalendar(final Calendar calendar) {
        this.holidayCalendar = Objects.requireNonNull(calendar, HOLIDAY_CALENDAR);
        this.settlementCalendar = null;
        given.remove(SETTLEMENT_CALENDAR);
        return given(HOLIDAY_CALENDAR);
    }

    /// Returns the holiday calendar.
    ///
    /// @return the calendar, never empty.
    public Optional<Calendar> getHolidayCalendar() {
        return Optional.of(holidayCalendar);
    }

    /// Sets the calendar that settlement is counted on, and never the payments'.
    ///
    /// @param settlementCalendarArg the calendar.
    /// @return this builder.
    public B setSettlementCalendar(final Calendar settlementCalendarArg) {
        this.settlementCalendar = Objects.requireNonNull(settlementCalendarArg, SETTLEMENT_CALENDAR);
        return given(SETTLEMENT_CALENDAR);
    }

    /// Sets the calendar of the payment dates, whatever the holiday calendar is.
    ///
    /// @param paymentCalendarArg the calendar.
    /// @return this builder.
    public B setPaymentCalendar(final Calendar paymentCalendarArg) {
        this.paymentCalendar = Objects.requireNonNull(paymentCalendarArg, PAYMENT_CALENDAR);
        return given(PAYMENT_CALENDAR);
    }

    /// Returns the calendar of the payment dates: the one set, or else the holiday calendar where it is not the
    /// market's default, or else the market's default payment calendar.
    ///
    /// @return the calendar, never empty.
    public Optional<Calendar> getPaymentCalendar() {
        if (paymentCalendar != null) {
            return Optional.of(paymentCalendar);
        }
        return Optional.of(holidayCalendar.equals(market.getDefaultCalendar())
                ? market.getDefaultPaymentCalendar() : holidayCalendar);
    }

    /// Sets what the bond pays, made by the caller, in place of the settings that a leg is made of: its dates, its
    /// notional and how it is repaid, its rate and how it accrues, the schedule, the ex-coupon rule and the indexation.
    /// None of those
    /// may be set beside it. Set it before building an option, which takes its default dates and price from it.
    ///
    /// @param legArg the leg.
    /// @return this builder.
    public B setLeg(final Leg legArg) {
        this.leg = Objects.requireNonNull(legArg, "leg");
        return self();
    }

    /// Returns the leg given whole.
    ///
    /// @return the leg, or empty if none was.
    public Optional<Leg> getLeg() {
        return Optional.ofNullable(leg);
    }

    /// Sets the date interest accrues from, which is the first the bond can settle on.
    ///
    /// @param date the date.
    /// @return this builder.
    public B setFirstSettleDate(final LocalDate date) {
        this.startDate = Objects.requireNonNull(date, START_DATE);
        return given(START_DATE);
    }

    /// Sets the date interest accrues from: another name for [#setFirstSettleDate(LocalDate)].
    ///
    /// @param date the date.
    /// @return this builder.
    public B setStartDate(final LocalDate date) {
        return setFirstSettleDate(date);
    }

    /// Returns the date interest accrues from: the leg's, where one was given.
    ///
    /// @return the date, or empty if it was not set.
    public Optional<LocalDate> getFirstSettleDate() {
        return leg != null ? Optional.of(leg.startDate()) : Optional.ofNullable(startDate);
    }

    /// Sets the maturity.
    ///
    /// @param date the date, before any adjustment to a business day.
    /// @return this builder.
    public B setMaturityDate(final LocalDate date) {
        this.maturityDate = Objects.requireNonNull(date, MATURITY_DATE);
        return given(MATURITY_DATE);
    }

    /// Returns the maturity, which an option expires on by default: the leg's, where one was given.
    ///
    /// @return the date, or empty if it was not set or the leg is perpetual.
    @Override
    public Optional<LocalDate> getMaturityDate() {
        if (leg == null) {
            return Optional.ofNullable(maturityDate);
        }
        return leg.maturity() instanceof Maturity.Dated dated ? Optional.of(dated.date()) : Optional.empty();
    }

    /// Sets the notional at the start; 100 by default. A negative one gives every amount and price its sign.
    ///
    /// @param notional the notional. `build()` refuses 0, and one that is not finite.
    /// @return this builder.
    public B setOriginalNotional(final double notional) {
        this.originalNotional = notional;
        return given(ORIGINAL_NOTIONAL);
    }

    /// Returns the notional at the start, whose size is an option's default price: the leg's, where one was given.
    ///
    /// @return the notional, never empty.
    @Override
    public Optional<Double> getOriginalNotional() {
        return Optional.of(leg != null ? leg.notional() : originalNotional);
    }

    /// Sets how the notional is repaid; all at par at the maturity by default ([BulletPrincipal#AT_PAR]).
    ///
    /// @param principalArg the pattern of the repayments.
    /// @return this builder.
    public B setPrincipal(final PrincipalTerms principalArg) {
        this.principal = Objects.requireNonNull(principalArg, PRINCIPAL);
        return given(PRINCIPAL);
    }

    /// Returns how the notional is repaid: as the leg says, where one was given.
    ///
    /// @return the pattern of the repayments.
    public PrincipalTerms getPrincipal() {
        return leg != null ? leg.principal() : principal;
    }

    /// Sets the rate of a coupon paid each period.
    ///
    /// @param annualRate the annual rate, as a decimal: 0.05 is 5%.
    /// @return this builder.
    public B setCouponRate(final double annualRate) {
        this.couponRate = annualRate;
        return given(COUPON_RATE);
    }

    /// Sets the rate of a coupon paid each period, from a fixed rate. Only its annual rate is used: the basis is set
    /// apart ([#setCouponRateBasis(InterestRateBasis)]).
    ///
    /// @param rate the rate.
    /// @return this builder.
    public B setCouponRate(final FixedRate rate) {
        return setCouponRate(rate.getAnnualRate());
    }

    /// Sets the rate of a coupon paid each period: another name for [#setCouponRate(double)].
    ///
    /// @param annualRate the annual rate, as a decimal.
    /// @return this builder.
    public B setAnnualRate(final double annualRate) {
        return setCouponRate(annualRate);
    }

    /// Returns the rate of the coupon paid each period.
    ///
    /// @return the annual rate, or empty if it was not set.
    public Optional<Double> getAnnualRate() {
        return Optional.ofNullable(couponRate);
    }

    /// Sets the day count, compounding and frequency of the periodic coupon.
    ///
    /// @param basis the basis.
    /// @return this builder.
    public B setCouponRateBasis(final InterestRateBasis basis) {
        this.couponBasis = Objects.requireNonNull(basis, "couponRateBasis");
        this.couponDayCountGiven = true;
        return given(COUPON_DAY_COUNT, COUPON_COMPOUNDING, COUPON_FREQUENCY);
    }

    /// Sets one basis for the periodic coupon and the yield.
    ///
    /// @param basis the basis.
    /// @return this builder.
    public B setBasis(final InterestRateBasis basis) {
        setCouponRateBasis(basis);
        return setYieldBasis(basis);
    }

    /// Sets the day count of the periodic coupon's amounts, and of its accrued interest unless
    /// [#setAccrualDayCount(DayCount)] is called. It takes the place of the market's convention for both.
    ///
    /// @param dayCount the day count.
    /// @return this builder.
    public B setCouponDayCount(final DayCount dayCount) {
        this.couponBasis = new InterestRateBasis(Objects.requireNonNull(dayCount, COUPON_DAY_COUNT),
                couponBasis.getCompounding(), couponBasis.getFrequency());
        this.couponDayCountGiven = true;
        return given(COUPON_DAY_COUNT);
    }

    /// Returns the day count of the periodic coupon.
    ///
    /// @return the day count, never empty.
    public Optional<DayCount> getCouponDayCount() {
        return Optional.of(couponBasis.getDayCount());
    }

    /// Returns whether the coupon's day count was given in place of the market's, whose convention for the amounts and
    /// the accrued interest then gives way to it.
    ///
    /// @return `true` if it was.
    public boolean isCouponDayCountGiven() {
        return couponDayCountGiven;
    }

    /// Sets the compounding of the periodic coupon's interest within a period.
    ///
    /// @param compounding the compounding.
    /// @return this builder.
    public B setCouponCompounding(final Compounding compounding) {
        this.couponBasis = new InterestRateBasis(couponBasis.getDayCount(),
                Objects.requireNonNull(compounding, COUPON_COMPOUNDING), couponBasis.getFrequency());
        return given(COUPON_COMPOUNDING);
    }

    /// Returns the compounding of the periodic coupon.
    ///
    /// @return the compounding, never empty.
    public Optional<Compounding> getCouponCompounding() {
        return Optional.of(couponBasis.getCompounding());
    }

    /// Sets how often the periodic coupon is paid.
    ///
    /// @param frequency the frequency.
    /// @return this builder.
    public B setCouponFrequency(final Frequency frequency) {
        this.couponBasis = new InterestRateBasis(couponBasis.getDayCount(), couponBasis.getCompounding(),
                Objects.requireNonNull(frequency, COUPON_FREQUENCY));
        return given(COUPON_FREQUENCY);
    }

    /// Returns how often the periodic coupon is paid.
    ///
    /// @return the frequency, never empty.
    public Optional<Frequency> getCouponFrequency() {
        return Optional.of(couponBasis.getFrequency());
    }

    /// Sets the day count of the periodic coupon's accrued interest alone: the amount of a coupon, an odd period's too,
    /// is what it is without this.
    ///
    /// @param dayCount the day count.
    /// @return this builder.
    public B setAccrualDayCount(final DayCount dayCount) {
        this.accrualDayCount = Objects.requireNonNull(dayCount, ACCRUAL_DAY_COUNT);
        return given(ACCRUAL_DAY_COUNT);
    }

    /// Returns the day count set for the periodic coupon's accrued interest.
    ///
    /// @return the day count, or empty where the coupon's or the market's convention gives it.
    public Optional<DayCount> getAccrualDayCount() {
        return Optional.ofNullable(accrualDayCount);
    }

    /// Sets how a payment's date moves to a business day.
    ///
    /// @param adjustment the adjustment.
    /// @return this builder.
    public B setDateAdjustment(final DateAdjustment adjustment) {
        this.dateAdjustment = Objects.requireNonNull(adjustment, DATE_ADJUSTMENT);
        return given(DATE_ADJUSTMENT);
    }

    /// Returns how a payment's date moves to a business day.
    ///
    /// @return the adjustment, never empty.
    public Optional<DateAdjustment> getDateAdjustment() {
        return Optional.of(dateAdjustment);
    }

    /// Sets how the redemption's date moves to a business day, where it does not move as the coupons do.
    ///
    /// @param adjustment the adjustment.
    /// @return this builder.
    public B setRedemptionAdjustment(final DateAdjustment adjustment) {
        this.redemptionAdjustment = Objects.requireNonNull(adjustment, REDEMPTION_ADJUSTMENT);
        return given(REDEMPTION_ADJUSTMENT);
    }

    /// Returns how the redemption's date moves to a business day, if that was set apart.
    ///
    /// @return the adjustment, or empty where it is the coupons'.
    public Optional<DateAdjustment> getRedemptionAdjustment() {
        return Optional.ofNullable(redemptionAdjustment);
    }

    /// Sets the roll convention of the periodic coupon's dates.
    ///
    /// @param convention the roll convention.
    /// @return this builder.
    public B setRollConvention(final RollConvention convention) {
        this.rollConvention = Objects.requireNonNull(convention, ROLL_CONVENTION);
        return given(ROLL_CONVENTION);
    }

    /// Returns the roll convention.
    ///
    /// @return the roll convention, never empty.
    public Optional<RollConvention> getRollConvention() {
        return Optional.of(rollConvention);
    }

    /// Sets the end of an irregular first coupon period.
    ///
    /// @param date the date.
    /// @return this builder.
    public B setFirstRegularDate(final LocalDate date) {
        this.firstRegularDate = Optional.of(date);
        return given(FIRST_REGULAR_DATE);
    }

    /// Returns the end of an irregular first coupon period.
    ///
    /// @return the date, or empty if it was not set.
    public Optional<LocalDate> getFirstRegularDate() {
        return firstRegularDate;
    }

    /// Sets the start of an irregular last coupon period.
    ///
    /// @param date the date.
    /// @return this builder.
    public B setLastRegularDate(final LocalDate date) {
        this.lastRegularDate = Optional.of(date);
        return given(LAST_REGULAR_DATE);
    }

    /// Returns the start of an irregular last coupon period.
    ///
    /// @return the date, or empty if it was not set.
    public Optional<LocalDate> getLastRegularDate() {
        return lastRegularDate;
    }

    /// Sets when the periodic coupon goes ex-coupon.
    ///
    /// @param rule the rule.
    /// @return this builder.
    public B setExCoupon(final ExCouponRule rule) {
        this.exCoupon = Optional.of(rule);
        return given(EX_COUPON);
    }

    /// Sets when the periodic coupon goes ex-coupon, or that it does not.
    ///
    /// @param rule the rule, or empty if a coupon is the buyer's until it is due.
    /// @return this builder.
    public B setExCoupon(final Optional<ExCouponRule> rule) {
        this.exCoupon = Objects.requireNonNull(rule, EX_COUPON);
        return given(EX_COUPON);
    }

    /// Returns when the periodic coupon goes ex-coupon.
    ///
    /// @return the rule, or empty if a coupon is the buyer's until it is due.
    public Optional<ExCouponRule> getExCoupon() {
        return exCoupon;
    }

    /// Sets how the bond's payments follow an index. Its coupon rate is then a real one, and so are its option prices.
    /// Its quotation stays [Quotations#NOMINAL], of the payments as the scenario projects them, until another is set:
    /// see [Quotations#real(NominalSwitch)]. It needs no offering yield, and takes none from its coupon.
    ///
    /// @param terms the indexation.
    /// @return this builder.
    public B setIndexation(final IndexationTerms terms) {
        return setIndexation(Optional.of(terms));
    }

    /// Sets how the bond's payments follow an index, or that they do not.
    ///
    /// @param terms the indexation, or empty for a nominal bond.
    /// @return this builder.
    public B setIndexation(final Optional<IndexationTerms> terms) {
        this.indexation = Objects.requireNonNull(terms, INDEXATION);
        return given(INDEXATION);
    }

    /// Returns how the bond's payments follow an index.
    ///
    /// @return the indexation, or empty for a nominal bond.
    public Optional<IndexationTerms> getIndexation() {
        return indexation;
    }

    /// Sets the rate of interest that is all paid at maturity, in place of a coupon each period.
    ///
    /// @param annualRate the annual rate, as a decimal: 0.05 is 5%.
    /// @return this builder.
    public B setInterestAtMaturity(final double annualRate) {
        this.maturityRate = annualRate;
        return given(INTEREST_AT_MATURITY);
    }

    /// Returns the rate of the interest paid at maturity.
    ///
    /// @return the annual rate, or empty if it was not set.
    public Optional<Double> getInterestAtMaturity() {
        return Optional.ofNullable(maturityRate);
    }

    /// Sets the day count, compounding and frequency of the interest paid at maturity. They are apart from the periodic
    /// coupon's because a market set afterwards leaves them.
    ///
    /// @param basis the basis.
    /// @return this builder.
    public B setMaturityInterestBasis(final InterestRateBasis basis) {
        setMaturityInterestDayCount(basis.getDayCount());
        setMaturityInterestFrequency(basis.getFrequency());
        return setMaturityInterestCompounding(basis.getCompounding());
    }

    /// Sets the day count of the interest paid at maturity.
    ///
    /// @param dayCount the day count.
    /// @return this builder.
    public B setMaturityInterestDayCount(final DayCount dayCount) {
        this.maturityDayCount = Objects.requireNonNull(dayCount, MATURITY_DAY_COUNT);
        return given(MATURITY_DAY_COUNT);
    }

    /// Returns the day count set for the interest paid at maturity.
    ///
    /// @return the day count, or empty where it is that of the market's default coupon basis.
    public Optional<DayCount> getMaturityInterestDayCount() {
        return Optional.ofNullable(maturityDayCount);
    }

    /// Sets the compounding frequency of the interest paid at maturity.
    ///
    /// @param frequency the frequency.
    /// @return this builder.
    public B setMaturityInterestFrequency(final Frequency frequency) {
        this.maturityFrequency = Objects.requireNonNull(frequency, MATURITY_FREQUENCY);
        return given(MATURITY_FREQUENCY);
    }

    /// Returns the compounding frequency set for the interest paid at maturity.
    ///
    /// @return the frequency, or empty where it is that of the market's default coupon basis.
    public Optional<Frequency> getMaturityInterestFrequency() {
        return Optional.ofNullable(maturityFrequency);
    }

    /// Sets the compounding of the interest paid at maturity.
    ///
    /// @param compounding the compounding.
    /// @return this builder.
    public B setMaturityInterestCompounding(final Compounding compounding) {
        this.maturityCompounding = Objects.requireNonNull(compounding, MATURITY_COMPOUNDING);
        return given(MATURITY_COMPOUNDING);
    }

    /// Returns the compounding set for the interest paid at maturity.
    ///
    /// @return the compounding, or empty where the market gives it.
    public Optional<Compounding> getMaturityInterestCompounding() {
        return Optional.ofNullable(maturityCompounding);
    }

    /// Sets the basis of the bond's yield, in place of the one the market's convention gives.
    ///
    /// @param basis the basis, with its final-period basis if it has one.
    /// @return this builder.
    public B setYieldBasis(final InterestRateBasis basis) {
        this.yieldBasis = Objects.requireNonNull(basis, YIELD_BASIS);
        this.yieldBasisGiven = true;
        return given(YIELD_BASIS);
    }

    /// Sets the day count of the bond's yield. The basis then counts as given whole, its other parts those of the
    /// market's default yield basis until they are set.
    ///
    /// @param dayCount the day count.
    /// @return this builder.
    public B setYieldDayCount(final DayCount dayCount) {
        return setYieldBasis(new InterestRateBasis(Objects.requireNonNull(dayCount, "yieldDayCount"),
                yieldBasis.getCompounding(), yieldBasis.getFrequency(), finalPeriodBasis()));
    }

    /// Returns the day count of the yield as it was set, or as the market's default yield basis has it.
    ///
    /// @return the day count, never empty.
    public Optional<DayCount> getYieldDayCount() {
        return Optional.of(yieldBasis.getDayCount());
    }

    /// Sets the compounding frequency of the bond's yield. The basis then counts as given whole, as for
    /// [#setYieldDayCount(DayCount)].
    ///
    /// @param frequency the frequency.
    /// @return this builder.
    public B setYieldFrequency(final Frequency frequency) {
        return setYieldBasis(new InterestRateBasis(yieldBasis.getDayCount(), yieldBasis.getCompounding(),
                Objects.requireNonNull(frequency, "yieldFrequency"), finalPeriodBasis()));
    }

    /// Returns the compounding frequency of the yield as it was set, or as the market's default yield basis has it.
    ///
    /// @return the frequency, never empty.
    public Optional<Frequency> getYieldFrequency() {
        return Optional.of(yieldBasis.getFrequency());
    }

    /// Sets the compounding of the bond's yield. The basis then counts as given whole, as for
    /// [#setYieldDayCount(DayCount)].
    ///
    /// @param compounding the compounding.
    /// @return this builder.
    public B setYieldCompounding(final Compounding compounding) {
        return setYieldBasis(new InterestRateBasis(yieldBasis.getDayCount(),
                Objects.requireNonNull(compounding, "yieldCompounding"), yieldBasis.getFrequency(),
                finalPeriodBasis()));
    }

    /// Returns the compounding of the yield as it was set, or as the market's default yield basis has it.
    ///
    /// @return the compounding, never empty.
    public Optional<Compounding> getYieldCompounding() {
        return Optional.of(yieldBasis.getCompounding());
    }

    /// Returns the yield's basis for the final period as it was set, or as the market's default yield basis has it.
    ///
    /// @return the basis, or empty if there is none.
    public Optional<InterestRateBasis> getYieldFinalPeriodBasis() {
        return yieldBasis.getFinalPeriodBasis();
    }

    /// Returns whether the yield basis, or a part of it, was given in place of the one the market's convention gives.
    ///
    /// @return `true` if it was.
    public boolean isYieldBasisGiven() {
        return yieldBasisGiven;
    }

    private @Nullable InterestRateBasis finalPeriodBasis() {
        return yieldBasis.getFinalPeriodBasis().orElse(null);
    }

    /// Sets whether the bond's price leaves out the accrued interest.
    ///
    /// @param convention the price convention.
    /// @return this builder.
    public B setPriceConvention(final PriceConvention convention) {
        this.priceConvention = Objects.requireNonNull(convention, PRICE_CONVENTION);
        return given(PRICE_CONVENTION);
    }

    /// Returns whether the bond's price leaves out the accrued interest.
    ///
    /// @return the price convention, never empty.
    public Optional<PriceConvention> getPriceConvention() {
        return Optional.of(priceConvention);
    }

    /// Sets how the bond is quoted; [Quotations#NOMINAL] by default.
    ///
    /// @param quotationArg the quotation.
    /// @return this builder.
    public B setQuotation(final Quotation quotationArg) {
        this.quotation = Objects.requireNonNull(quotationArg, QUOTATION);
        return given(QUOTATION);
    }

    /// Returns how the bond is quoted.
    ///
    /// @return the quotation.
    public Quotation getQuotation() {
        return quotation;
    }

    /// Sets the price the bond was first sold at; its original notional by default.
    ///
    /// @param price the price, for the original notional.
    /// @return this builder.
    public B setOfferingPrice(final double price) {
        this.offeringPrice = price;
        return given("offeringPrice");
    }

    /// Returns the price the bond was first sold at.
    ///
    /// @return the price, or empty if it was not set.
    public Optional<Double> getOfferingPrice() {
        return Optional.ofNullable(offeringPrice);
    }

    /// Sets the yield the bond was first sold at. A bond with a coupon rate has that rate by default. One without must
    /// be given it, unless its payments follow an index: such a bond has none by default.
    ///
    /// @param yield the yield, as a decimal.
    /// @return this builder.
    public B setOfferingYield(final double yield) {
        this.offeringYield = yield;
        return given("offeringYield");
    }

    /// Returns the yield the bond was first sold at.
    ///
    /// @return the yield, or empty if it was not set.
    public Optional<Double> getOfferingYield() {
        return Optional.ofNullable(offeringYield);
    }

    /// Sets whether the offering yield of a bond that pays its interest at maturity is the rate of that interest where
    /// it is not set. It is not by default, and is for a US municipal note.
    ///
    /// @param fromInterest whether it is.
    /// @return this builder.
    public B setOfferingYieldFromInterest(final boolean fromInterest) {
        this.offeringYieldFromInterest = fromInterest;
        return given("offeringYieldFromInterest");
    }

    /// Returns whether the offering yield of a bond that pays its interest at maturity is the rate of that interest
    /// where it is not set.
    ///
    /// @return `true` if it is.
    public boolean isOfferingYieldFromInterest() {
        return offeringYieldFromInterest;
    }

    /// Adds an option. Its price, and the amount of a partial call, are sizes: on a negative notional they are paid
    /// with the notional's sign.
    ///
    /// @param option the option.
    /// @return this builder.
    @Override
    public B addOption(final EmbeddedOption option) {
        options.add(Objects.requireNonNull(option, "option"));
        return self();
    }

    /// Sets the options, in place of any there are.
    ///
    /// @param optionsArg the options, none to clear them.
    /// @return this builder.
    public B setOptions(final List<EmbeddedOption> optionsArg) {
        final List<EmbeddedOption> replacements = List.copyOf(Objects.requireNonNull(optionsArg, "options"));
        options.clear();
        options.addAll(replacements);
        return self();
    }

    /// Returns the options added so far.
    ///
    /// @return the options, unmodifiable: [#setOptions(List)] changes them.
    @Override
    public List<EmbeddedOption> getOptions() {
        return List.copyOf(options);
    }

    @Override
    public int getDefaultCallNoticeDays() {
        return market.getDefaultCallNoticeDays();
    }

    /// Takes every setting of a bond's terms, its leg given whole, in place of what there is.
    ///
    /// @param terms the terms.
    /// @return this builder.
    protected final B setTerms(final BondTerms terms) {
        setMarket(terms.market());
        setLeg(terms.leg());
        terms.yieldBasis().ifPresent(this::setYieldBasis);
        setPriceConvention(terms.priceConvention());
        setQuotation(terms.quotation());
        setHolidayCalendar(terms.settlementCalendar());
        setOfferingPrice(terms.offering().price());
        terms.offering().yield().ifPresent(this::setOfferingYield);
        return setOptions(terms.options());
    }

    /// Marks the settings that a copy of a bond keeps whatever it is given afterwards (F-002 design section 2.5): the
    /// offering's price and yield, and the basis of interest at maturity.
    ///
    /// @param terms the terms of the bond, made from these settings.
    protected final void keepResolved(final BondTerms terms) {
        this.offeringPrice = terms.offering().price();
        if (terms.offering().yield().isPresent()) {
            this.offeringYield = terms.offering().yield().getAsDouble();
        }
        if (maturityRate != null && leg == null) {
            terms.leg().coupons().getFirst().coupon().rateBasis().ifPresent(this::setMaturityInterestBasis);
        }
    }

    /// Makes the terms from the settings.
    ///
    /// @return the terms.
    /// @throws IncompleteBuilderException naming a setting that is needed and was not made.
    /// @throws IllegalArgumentException naming the settings that do not go together, or as the constructors of
    ///         [BondTerms] and [Leg] do.
    protected final BondTerms buildTerms() {
        if (leg != null) {
            refuse(OF_LEG, "leg");
            return terms(leg, yieldBasisGiven ? Optional.of(yieldBasis) : defaultYieldBasis(leg),
                    offeringYield != null ? OptionalDouble.of(offeringYield) : OptionalDouble.empty());
        }
        checkCouponSettings();
        final LocalDate start = Required.setting(startDate, "startDate, the first settle date,");
        final LocalDate maturity = Required.setting(maturityDate, MATURITY_DATE);
        final OptionalDouble yield = resolvedOfferingYield();
        if (couponRate != null) {
            return periodic(couponRate, start, maturity, yield);
        }
        final CouponTerms coupon = maturityRate != null
                ? new InterestAtMaturityTerms(maturityRate, maturityBasis()) : new NoCoupon();
        final Leg terms = leg(start, maturity, coupon, Period.ZERO);
        return terms(terms, yieldBasisGiven ? Optional.of(yieldBasis) : defaultYieldBasis(terms), yield);
    }

    private BondTerms periodic(final double rate, final LocalDate start, final LocalDate maturity,
            final OptionalDouble yield) {
        final Period period = couponBasis.getFrequency().getPeriod();
        final PeriodicSchedule schedule = schedule(period).schedule(start, maturity);
        final BondDefaults.Periodic defaults = BondDefaults.periodic(market, schedule, couponBasis.getDayCount(),
                couponDayCountGiven);
        final FixedCouponTerms coupon = FixedCouponTerms.builder().setRate(rate).setBasis(couponBasis)
                .setAmountRule(defaults.amountRule()).setAccrualDayCount(defaults.accrualDayCount()).build();
        final CouponTerms accrued = accrualDayCount != null ? coupon.accruingOn(accrualDayCount) : coupon;
        return terms(leg(start, maturity, accrued, period),
                Optional.of(yieldBasisGiven ? yieldBasis : defaults.yieldBasis(market, couponBasis.getFrequency())),
                yield);
    }

    /// The yield basis of a leg by the market's rules. Where they give none, a quotation with its own needs none.
    private Optional<InterestRateBasis> defaultYieldBasis(final Leg terms) {
        try {
            return Optional.of(BondDefaults.yieldBasis(market, terms));
        } catch (final IncompleteBuilderException e) {
            if (quotation.givesYieldBasis()) {
                return Optional.empty();
            }
            throw e;
        }
    }

    private BondTerms terms(final Leg terms, final Optional<InterestRateBasis> basis, final OptionalDouble yield) {
        return new BondTerms(market, terms, options, basis, priceConvention, quotation,
                settlementCalendar != null ? settlementCalendar : holidayCalendar,
                new Offering(offeringPrice != null ? offeringPrice : terms.notional(), yield));
    }

    private Leg leg(final LocalDate start, final LocalDate maturity, final CouponTerms coupon, final Period period) {
        return Leg.builder().setSide(Side.RECEIVE).setCurrency(market.getCurrency()).setNotional(originalNotional)
                .setStartDate(start).setMaturityDate(maturity)
                .addCoupons(new CouponSegment(start, coupon, schedule(period)))
                .setPrincipal(principal).setIndexation(indexation).build();
    }

    private ScheduleTerms schedule(final Period period) {
        final ScheduleTerms.Builder schedule = ScheduleTerms.builder().setPeriod(period).setRoll(rollConvention)
                .setFirstRegularDate(firstRegularDate).setLastRegularDate(lastRegularDate)
                .setCalendar(getPaymentCalendar().orElseThrow()).setCouponAdjustment(dateAdjustment)
                .setExCoupon(exCoupon);
        getRedemptionAdjustment().ifPresent(schedule::setRedemptionAdjustment);
        return schedule.build();
    }

    private InterestRateBasis maturityBasis() {
        final InterestRateBasis coupon = market.getDefaultCouponRateBasis();
        return new InterestRateBasis(getMaturityInterestDayCount().orElse(coupon.getDayCount()),
                getMaturityInterestCompounding()
                        .or(() -> market.getMarketConvention().getInterestAtMaturityAccrualCompounding())
                        .orElse(coupon.getCompounding()),
                getMaturityInterestFrequency().orElse(coupon.getFrequency()));
    }

    /// The yield of an indexed bond has no default: its rate is a real one.
    private OptionalDouble resolvedOfferingYield() {
        if (offeringYield != null) {
            return OptionalDouble.of(offeringYield);
        }
        if (indexation.isPresent()) {
            return OptionalDouble.empty();
        }
        if (couponRate != null) {
            return OptionalDouble.of(couponRate);
        }
        if (maturityRate != null && offeringYieldFromInterest) {
            return OptionalDouble.of(maturityRate);
        }
        throw new IncompleteBuilderException("offeringYield is required for a bond with no couponRate: set either");
    }

    /// Refuses settings that would do nothing, or that say a rate was forgotten.
    private void checkCouponSettings() {
        if (couponRate != null) {
            if (maturityRate != null) {
                throw new IllegalArgumentException("couponRate and interestAtMaturity cannot both be set: a bond "
                        + "pays its interest each period or at maturity");
            }
            refuse(AT_MATURITY, COUPON_RATE);
            return;
        }
        if (maturityRate != null) {
            refuse(PERIODIC, INTEREST_AT_MATURITY);
            return;
        }
        require(COUPON_RATE, PERIODIC);
        require(INTEREST_AT_MATURITY, AT_MATURITY);
    }

    private void refuse(final Collection<String> settings, final String beside) {
        final Set<String> both = both(settings);
        if (!both.isEmpty()) {
            throw new IllegalArgumentException(String.join(", ", both) + " cannot be set beside " + beside
                    + ", where it would do nothing");
        }
    }

    private void require(final String setting, final Collection<String> settings) {
        final Set<String> both = both(settings);
        if (!both.isEmpty()) {
            throw new IncompleteBuilderException(setting + " is required: " + String.join(", ", both)
                    + " was set, and does nothing without it");
        }
    }

    private Set<String> both(final Collection<String> settings) {
        final Set<String> both = new TreeSet<>(given);
        both.retainAll(settings);
        return both;
    }
}
