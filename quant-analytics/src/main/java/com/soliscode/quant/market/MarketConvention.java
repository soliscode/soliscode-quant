/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCount;

/// The parameters of a bond market's price, yield and accrued-interest convention (F-006 design section 4), which
/// its bonds take when they are built. Each parameterizes the calculation; none names a kind of bond or market, so a
/// market for another country or a variant is configuration alone (requirements R-22). Options are not part of it:
/// a bond's option convention and its styles' notice days are its own (requirements D-5).
///
/// The parameters:
/// - **Discount time**: the time to a payment, as the yield basis's year fraction or as a number of the bond's coupon
///   periods ([CouponPeriodDayCount], design 3.1). It also sets the rule for a fixed coupon's amount: with the time in
///   coupon periods a regular coupon pays exactly R/M (SSCM, requirements R-07); otherwise the rate times its day
///   count's fraction.
/// - **Period length E**: with the time in coupon periods, E counted by the inner day count or the nominal 360/M
///   days (FINRA Rule 11620(b)); a nominal E applies only with a 30/360 inner day count.
/// - **Short first period**: with the time in coupon periods, the period a short first coupon period is a share of:
///   the quasi-coupon period that ends at the first coupon (SSCM), or its own length from the dated date (MSRB Rule
///   G-33(b), the user's decision for municipals; [CouponPeriodDayCount.ShortFirstPeriod], design 3.1).
/// - **Month-end inner day count**: for a bond paying on month ends, the inner day count in place of its coupon day
///   count (30/360 PSA, after TBMA *Standard Formulas* SF E.1), if any.
/// - **Final-period compounding**: the compounding of the final coupon period, if the convention discounts it
///   differently; a bond's yield basis then holds a final-period basis with this compounding on its own day count and
///   frequency ([com.soliscode.quant.rate.InterestRateBasis#getFinalPeriodBasis()], design 3.2).
/// - **Final-period day count**: the day count of that final-period basis in place of the yield basis's own, if any
///   (F-002 requirements R-31): Canada, for one, discounts the last period with simple interest on actual/365. With no
///   final-period compounding, the final-period basis compounds as the yield basis does.
/// - **Final-period start**: when a stream of cash flows is in its final period ([FinalPeriodStart]).
/// - **Accrual**: the day count of a coupon's accrued interest: the coupon's own day count, the fraction of its
///   coupon period, or a given day count (design 3.3).
/// - **Discount to**: whether a cash flow is discounted to its payment date or its scheduled date (requirements
///   D-7), or to its scheduled date but for the redemption (F-002 requirements R-32).
/// - **Notice after trade**: the days after the trade date before notice of a call may be given, ahead of an
///   option's notice days (MSRB Rule G-15(c)(iv)(B): "a notice of call may be issued on the day after trade date or
///   on any subsequent date").
/// - **Interest-at-maturity basis**: the yield basis of an interest-at-maturity bond with none given, a
///   [YieldBasisRule] made from its issue date and accrual day count (MSRB Rule G-33(b)(i)(A)'s 1 + ((DIR &minus;
///   A)/B)&middot;Y, `SIMPLE` from the issue date, for the US markets); with none, the market's default yield basis.
/// - **Interest-at-maturity accrual compounding**: the compounding of an interest-at-maturity bond's accrual where
///   the caller gives none (G-33(b)(i)(A)'s (DIR/B)&middot;R&middot;100, `SIMPLE`, for the US markets); with none,
///   the market's default coupon basis's.
/// - **Zero-coupon convention**: how the market's zero-coupon bonds get their yield basis ([ZeroCouponConvention]).
/// - **Yield solver**: the accuracy, evaluations and bounds of the yield solver (requirements D-8), if the convention
///   sets one. With one set, a yield is solved within it, and a closed-form yield (an option-free zero's) outside its
///   bounds is refused, as a solved one is. With none, a yield is solved with the default yield solver
///   ([com.soliscode.quant.math.solver.SolverMethod#NEWTON_BISECTION], an accuracy of 1e-5 on the yield and 1e-6 on
///   the present value, at most 20 evaluations, for yields from -10% to 20%; F-001 design section 12.4) and a
///   closed-form yield is returned whatever it is, as before F-006.
///
/// [#DEFAULT] reproduces the calculation as it was before F-006: the discount time as the yield basis's year fraction
/// (a short first period in its quasi-coupon period, should the time in coupon periods be set), no final-period
/// basis, a final period that starts on the last regular date, accrual by the coupon's day count, discounting to the
/// payment date, no days of notice after trade, interest-at-maturity bonds on the market's yield and coupon bases,
/// zeros on the market's yield basis, and no yield solver configuration of its own (the default yield solver for a
/// solved yield, no bounds on a closed-form one).
///
/// Instances are immutable; build one with [#builder()].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class MarketConvention {

    /// The convention as the calculation was before F-006, for a market with none of its own.
    public static final MarketConvention DEFAULT = builder().build();

    private final DiscountTime discountTime;
    private final CouponPeriodDayCount.PeriodLength periodLength;
    private final CouponPeriodDayCount.ShortFirstPeriod shortFirstPeriod;
    private final @Nullable DayCount monthEndDayCount;
    private final @Nullable Compounding finalPeriodCompounding;
    private final @Nullable DayCount finalPeriodDayCount;
    private final FinalPeriodStart finalPeriodStart;
    private final Accrual accrual;
    private final @Nullable DayCount accrualDayCount;
    private final DiscountTo discountTo;
    private final int noticeAfterTradeDays;
    private final @Nullable YieldBasisRule interestAtMaturityBasis;
    private final @Nullable Compounding interestAtMaturityAccrualCompounding;
    private final ZeroCouponConvention zeroCouponConvention;
    private final @Nullable SolverConfig yieldSolverConfig;

    /// The time over which a payment is discounted from settlement.
    public enum DiscountTime {

        /// The year fraction to the payment by the yield basis's own day count; coupons pay the rate times their day
        /// count's period fraction ([com.soliscode.quant.cashflows.FixedCoupon.AmountRule#DAY_COUNT]), as before
        /// F-006.
        YEAR_FRACTION,

        /// A number of the bond's coupon periods, "K &minus; 1 + (E &minus; A)/E" for the K-th payment (SSCM, as MSRB
        /// Rule G-33(b)(i)(B) states it; [CouponPeriodDayCount]); a regular coupon pays exactly R/M and an odd one R
        /// times its accrual fraction ([com.soliscode.quant.cashflows.FixedCoupon.AmountRule#COUPON_PERIODS],
        /// requirements R-07).
        COUPON_PERIODS
    }

    /// The day count of a coupon's accrued interest.
    public enum Accrual {

        /// The day count of the coupon's amount.
        COUPON_DAY_COUNT,

        /// The fraction A/E of the coupon period elapsed, so that accrued interest is (A/E)&middot;(R/M) (SSCM,
        /// requirements R-07).
        COUPON_PERIOD_FRACTION,

        /// A day count the convention gives ([MarketConvention#getAccrualDayCount()]), such as municipals' 30/360
        /// over 360 (MSRB Rule G-33(a)).
        ACCRUAL_DAY_COUNT
    }

    /// The date a cash flow is discounted to (requirements D-7).
    public enum DiscountTo {

        /// The payment date, adjusted to a business day.
        PAYMENT_DATE,

        /// The scheduled date, before the business-day adjustment, as SSCM, MSRB Rule G-33 and 31 CFR Part 356,
        /// Appendix B count.
        SCHEDULED_DATE,

        /// The scheduled date, but the payment date for the final redemption and what is scheduled on its date (F-002
        /// requirements R-32). Spain's bonds count so: Orden ECM/2/2026, article 14, takes the theoretical dates
        /// "excepto para el vencimiento [...] correspondiente a la fecha de amortizaci&oacute;n final de la
        /// emisi&oacute;n, en que se tomar&aacute; como fecha de vencimiento la fecha real de pago".
        SCHEDULED_EXCEPT_REDEMPTION;

        /// Returns the date that each cash flow of a schedule is discounted to.
        ///
        /// @param cashflows the schedule, whose final redemption [#SCHEDULED_EXCEPT_REDEMPTION] reads. With no
        ///                  principal payment it discounts each cash flow to its scheduled date.
        /// @return the function giving the date.
        /// @throws NullPointerException if `cashflows` is `null`.
        public Function<Cashflow, LocalDate> dateFor(final CashflowSchedule cashflows) {
            Objects.requireNonNull(cashflows, "cashflows");
            return switch (this) {
                case PAYMENT_DATE -> Cashflow::getDate;
                case SCHEDULED_DATE -> Cashflow::getScheduledDate;
                case SCHEDULED_EXCEPT_REDEMPTION -> {
                    final Optional<LocalDate> redemption = cashflows.finalRedemption()
                            .map(PrincipalPayment::getScheduledDate);
                    yield redemption.isEmpty() ? Cashflow::getScheduledDate
                            : cashflow -> cashflow.getScheduledDate().equals(redemption.get())
                                    ? cashflow.getDate() : cashflow.getScheduledDate();
                }
            };
        }
    }

    /// When a stream of cash flows is in its final period, and so is discounted by the yield basis's final-period
    /// basis (F-002 requirements R-31, design section 5).
    public enum FinalPeriodStart {

        /// From the last period date before the stream's redemption: settlement lies in the period that ends with it.
        LAST_REGULAR_DATE,

        /// Once every cash flow the buyer still receives is scheduled on the date of the stream's redemption, so from
        /// the first settlement without the coupon before the last. Australia's Treasury Bonds count so: AFMA, *Long
        /// Term Government Debt Securities Conventions*, July 2020. Terms with no interest payment, such as a zero's,
        /// keep [#LAST_REGULAR_DATE].
        ONE_PAYMENT_DATE_REMAINS
    }

    private MarketConvention(final Builder builder) {
        this.discountTime = builder.discountTime;
        this.periodLength = builder.periodLength;
        this.shortFirstPeriod = builder.shortFirstPeriod;
        this.monthEndDayCount = builder.monthEndDayCount;
        this.finalPeriodCompounding = builder.finalPeriodCompounding;
        this.finalPeriodDayCount = builder.finalPeriodDayCount;
        this.finalPeriodStart = builder.finalPeriodStart;
        this.accrual = builder.accrual;
        this.accrualDayCount = builder.accrualDayCount;
        this.discountTo = builder.discountTo;
        this.noticeAfterTradeDays = builder.noticeAfterTradeDays;
        this.interestAtMaturityBasis = builder.interestAtMaturityBasis;
        this.interestAtMaturityAccrualCompounding = builder.interestAtMaturityAccrualCompounding;
        this.zeroCouponConvention = builder.zeroCouponConvention;
        this.yieldSolverConfig = builder.yieldSolverConfig;
    }

    /// A builder with the values of [#DEFAULT].
    ///
    /// @return a new builder
    public static Builder builder() {
        return new Builder();
    }

    /// A builder that starts from this convention's values.
    ///
    /// @return a new builder
    public Builder toBuilder() {
        final Builder builder = new Builder();
        builder.discountTime = discountTime;
        builder.periodLength = periodLength;
        builder.shortFirstPeriod = shortFirstPeriod;
        builder.monthEndDayCount = monthEndDayCount;
        builder.finalPeriodCompounding = finalPeriodCompounding;
        builder.finalPeriodDayCount = finalPeriodDayCount;
        builder.finalPeriodStart = finalPeriodStart;
        builder.accrual = accrual;
        builder.accrualDayCount = accrualDayCount;
        builder.discountTo = discountTo;
        builder.noticeAfterTradeDays = noticeAfterTradeDays;
        builder.interestAtMaturityBasis = interestAtMaturityBasis;
        builder.interestAtMaturityAccrualCompounding = interestAtMaturityAccrualCompounding;
        builder.zeroCouponConvention = zeroCouponConvention;
        builder.yieldSolverConfig = yieldSolverConfig;
        return builder;
    }

    /// The time over which a payment is discounted: the yield basis's year fraction, or a number of the bond's coupon
    /// periods.
    ///
    /// @return the discount time
    public DiscountTime getDiscountTime() {
        return discountTime;
    }

    /// The number of days E in a coupon period, with the discount time in coupon periods: counted, or the nominal
    /// 360/M (FINRA Rule 11620(b)).
    ///
    /// @return the period-length rule
    public CouponPeriodDayCount.PeriodLength getPeriodLength() {
        return periodLength;
    }

    /// The period a short first coupon period is a share of, with the discount time in coupon periods: the
    /// quasi-coupon period that ends at the first coupon (SSCM), or the short period itself (MSRB Rule G-33(b)).
    ///
    /// @return the short-first-period rule
    public CouponPeriodDayCount.ShortFirstPeriod getShortFirstPeriod() {
        return shortFirstPeriod;
    }

    /// The inner day count for a bond paying on month ends, in place of its coupon day count.
    ///
    /// @return the month-end day count, or empty for none
    public Optional<DayCount> getMonthEndDayCount() {
        return Optional.ofNullable(monthEndDayCount);
    }

    /// The compounding of the final coupon period, if the convention discounts it differently from the others.
    ///
    /// @return the final-period compounding, or empty for none
    public Optional<Compounding> getFinalPeriodCompounding() {
        return Optional.ofNullable(finalPeriodCompounding);
    }

    /// The day count of the final coupon period, if the convention counts it differently from the others.
    ///
    /// @return the final-period day count, or empty for the yield basis's own
    public Optional<DayCount> getFinalPeriodDayCount() {
        return Optional.ofNullable(finalPeriodDayCount);
    }

    /// When a stream of cash flows is in its final period.
    ///
    /// @return the final-period start
    public FinalPeriodStart getFinalPeriodStart() {
        return finalPeriodStart;
    }

    /// The day count of a coupon's accrued interest.
    ///
    /// @return the accrual rule
    public Accrual getAccrual() {
        return accrual;
    }

    /// The day count given for accrued interest, present exactly when [#getAccrual()] is [Accrual#ACCRUAL_DAY_COUNT].
    ///
    /// @return the accrual day count, or empty
    public Optional<DayCount> getAccrualDayCount() {
        return Optional.ofNullable(accrualDayCount);
    }

    /// The date a cash flow is discounted to: its payment date, or its scheduled date.
    ///
    /// @return the date discounted to
    public DiscountTo getDiscountTo() {
        return discountTo;
    }

    /// The days after the trade date before notice of a call may be given, ahead of an option's notice days (MSRB
    /// Rule G-15(c)(iv)(B): 1, notice "on the day after trade date").
    ///
    /// @return the days of notice after trade, zero or more
    public int getNoticeAfterTradeDays() {
        return noticeAfterTradeDays;
    }

    /// The yield basis of an interest-at-maturity bond with none given.
    ///
    /// @return the interest-at-maturity basis, or empty for the market's default yield basis
    public Optional<YieldBasisRule> getInterestAtMaturityBasis() {
        return Optional.ofNullable(interestAtMaturityBasis);
    }

    /// The compounding of an interest-at-maturity bond's accrual where the caller gives none.
    ///
    /// @return the accrual compounding, or empty for the market's default coupon basis's
    public Optional<Compounding> getInterestAtMaturityAccrualCompounding() {
        return Optional.ofNullable(interestAtMaturityAccrualCompounding);
    }

    /// How the market's zero-coupon bonds get their yield basis.
    ///
    /// @return the zero-coupon convention
    public ZeroCouponConvention getZeroCouponConvention() {
        return zeroCouponConvention;
    }

    /// The yield solver's accuracy, evaluations and bounds, if the convention sets them.
    ///
    /// @return the solver configuration, or empty for the default yield solver in a solve (the class's description
    ///     gives it) and no bounds on a closed-form yield
    public Optional<SolverConfig> getYieldSolverConfig() {
        return Optional.ofNullable(yieldSolverConfig);
    }

    /// Equal when every parameter is; solver configurations are compared by their accuracy, evaluations and bounds.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is an equal convention
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof MarketConvention other && discountTime == other.discountTime
            && periodLength == other.periodLength && shortFirstPeriod == other.shortFirstPeriod
            && Objects.equals(monthEndDayCount, other.monthEndDayCount)
            && sameFinalPeriod(other) && accrual == other.accrual
            && Objects.equals(accrualDayCount, other.accrualDayCount) && discountTo == other.discountTo
            && noticeAfterTradeDays == other.noticeAfterTradeDays
            && Objects.equals(interestAtMaturityBasis, other.interestAtMaturityBasis)
            && Objects.equals(interestAtMaturityAccrualCompounding, other.interestAtMaturityAccrualCompounding)
            && zeroCouponConvention.equals(other.zeroCouponConvention)
            && sameSolverConfig(yieldSolverConfig, other.yieldSolverConfig);
    }

    private boolean sameFinalPeriod(final MarketConvention other) {
        return Objects.equals(finalPeriodCompounding, other.finalPeriodCompounding)
            && Objects.equals(finalPeriodDayCount, other.finalPeriodDayCount)
            && finalPeriodStart == other.finalPeriodStart;
    }

    /// The hash code of the parameters.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return Objects.hash(discountTime, periodLength, shortFirstPeriod, monthEndDayCount, finalPeriodCompounding,
            finalPeriodDayCount, finalPeriodStart, accrual, accrualDayCount, discountTo, noticeAfterTradeDays,
            interestAtMaturityBasis,
            interestAtMaturityAccrualCompounding, zeroCouponConvention, solverConfigHash(yieldSolverConfig));
    }

    /// The parameters.
    ///
    /// @return the string
    @Override
    public String toString() {
        return "MarketConvention[discountTime=" + discountTime + ", periodLength=" + periodLength
            + ", shortFirstPeriod=" + shortFirstPeriod + ", monthEndDayCount=" + monthEndDayCount
            + ", finalPeriodCompounding=" + finalPeriodCompounding
            + ", finalPeriodDayCount=" + finalPeriodDayCount + ", finalPeriodStart=" + finalPeriodStart
            + ", accrual=" + accrual + (accrualDayCount == null ? "" : " " + accrualDayCount)
            + ", discountTo=" + discountTo + ", noticeAfterTradeDays=" + noticeAfterTradeDays
            + ", interestAtMaturityBasis=" + interestAtMaturityBasis
            + ", interestAtMaturityAccrualCompounding=" + interestAtMaturityAccrualCompounding
            + ", zeroCouponConvention=" + zeroCouponConvention + ", yieldSolverConfig="
            + (yieldSolverConfig == null ? "none" : "[method=" + yieldSolverConfig.getMethod().map(Enum::name)
                .orElse("default") + ", accuracy=" + yieldSolverConfig.getAccuracy() + ", functionAccuracy="
                + yieldSolverConfig.getFunctionAccuracy() + ", maxEvals=" + yieldSolverConfig.getMaxEvals()
                + ", bounds=[" + yieldSolverConfig.getMinValue() + ", " + yieldSolverConfig.getMaxValue() + "]]")
            + "]";
    }

    private static int solverConfigHash(final @Nullable SolverConfig config) {
        return config == null ? 0 : Objects.hash(config.getMethod(), config.getAccuracy(),
            config.getFunctionAccuracy(), config.getMaxEvals(), config.getMinValue(), config.getMaxValue());
    }

    private static boolean sameSolverConfig(final @Nullable SolverConfig a, final @Nullable SolverConfig b) {
        if (a == null || b == null) {
            return a == null && b == null;
        }
        return a.getMethod().equals(b.getMethod()) && Double.compare(a.getAccuracy(), b.getAccuracy()) == 0
            && Double.compare(a.getFunctionAccuracy(), b.getFunctionAccuracy()) == 0
            && a.getMaxEvals() == b.getMaxEvals()
            && Double.compare(a.getMinValue(), b.getMinValue()) == 0
            && Double.compare(a.getMaxValue(), b.getMaxValue()) == 0;
    }

    /// A builder for [MarketConvention]s, starting from the values of [MarketConvention#DEFAULT].
    public static final class Builder {

        private DiscountTime discountTime = DiscountTime.YEAR_FRACTION;
        private CouponPeriodDayCount.PeriodLength periodLength = CouponPeriodDayCount.PeriodLength.COUNTED;
        private CouponPeriodDayCount.ShortFirstPeriod shortFirstPeriod =
            CouponPeriodDayCount.ShortFirstPeriod.QUASI_COUPON_PERIOD;
        private @Nullable DayCount monthEndDayCount;
        private @Nullable Compounding finalPeriodCompounding;
        private @Nullable DayCount finalPeriodDayCount;
        private FinalPeriodStart finalPeriodStart = FinalPeriodStart.LAST_REGULAR_DATE;
        private Accrual accrual = Accrual.COUPON_DAY_COUNT;
        private @Nullable DayCount accrualDayCount;
        private DiscountTo discountTo = DiscountTo.PAYMENT_DATE;
        private int noticeAfterTradeDays;
        private @Nullable YieldBasisRule interestAtMaturityBasis;
        private @Nullable Compounding interestAtMaturityAccrualCompounding;
        private ZeroCouponConvention zeroCouponConvention = ZeroCouponConvention.DEFAULT;
        private @Nullable SolverConfig yieldSolverConfig;

        private Builder() {
        }

        /// Sets the time over which a payment is discounted: the yield basis's year fraction, or a number of the
        /// bond's coupon periods.
        ///
        /// @param discountTimeArg the discount time
        /// @return this builder
        /// @throws NullPointerException if `discountTimeArg` is `null`
        public Builder setDiscountTime(final DiscountTime discountTimeArg) {
            this.discountTime = Objects.requireNonNull(discountTimeArg, "discountTime");
            return this;
        }

        /// Sets how the length E of a coupon period is found.
        ///
        /// @param periodLengthArg the period-length rule
        /// @return this builder
        /// @throws NullPointerException if `periodLengthArg` is `null`
        public Builder setPeriodLength(final CouponPeriodDayCount.PeriodLength periodLengthArg) {
            this.periodLength = Objects.requireNonNull(periodLengthArg, "periodLength");
            return this;
        }

        /// Sets the period a short first coupon period is a share of, with the discount time in coupon periods.
        ///
        /// @param shortFirstPeriodArg the short-first-period rule
        /// @return this builder
        /// @throws NullPointerException if `shortFirstPeriodArg` is `null`
        public Builder setShortFirstPeriod(final CouponPeriodDayCount.ShortFirstPeriod shortFirstPeriodArg) {
            this.shortFirstPeriod = Objects.requireNonNull(shortFirstPeriodArg, "shortFirstPeriod");
            return this;
        }

        /// Sets the inner day count for a bond paying on month ends.
        ///
        /// @param dayCount the month-end day count
        /// @return this builder
        /// @throws NullPointerException if `dayCount` is `null`
        public Builder setMonthEndDayCount(final DayCount dayCount) {
            this.monthEndDayCount = Objects.requireNonNull(dayCount, "dayCount");
            return this;
        }

        /// Removes the month-end day count, so that a bond paying on month ends keeps its coupon day count.
        ///
        /// @return this builder
        public Builder clearMonthEndDayCount() {
            this.monthEndDayCount = null;
            return this;
        }

        /// Sets the compounding of the final coupon period.
        ///
        /// @param compounding the final-period compounding
        /// @return this builder
        /// @throws NullPointerException if `compounding` is `null`
        public Builder setFinalPeriodCompounding(final Compounding compounding) {
            this.finalPeriodCompounding = Objects.requireNonNull(compounding, "compounding");
            return this;
        }

        /// Removes the final-period compounding, so that the final period is discounted as the others.
        ///
        /// @return this builder
        public Builder clearFinalPeriodCompounding() {
            this.finalPeriodCompounding = null;
            return this;
        }

        /// Sets the day count of the final coupon period.
        ///
        /// @param dayCount the final-period day count
        /// @return this builder
        /// @throws NullPointerException if `dayCount` is `null`
        public Builder setFinalPeriodDayCount(final DayCount dayCount) {
            this.finalPeriodDayCount = Objects.requireNonNull(dayCount, "dayCount");
            return this;
        }

        /// Removes the final-period day count, so that the final period is counted as the others.
        ///
        /// @return this builder
        public Builder clearFinalPeriodDayCount() {
            this.finalPeriodDayCount = null;
            return this;
        }

        /// Sets when a stream of cash flows is in its final period.
        ///
        /// @param finalPeriodStartArg the final-period start
        /// @return this builder
        /// @throws NullPointerException if `finalPeriodStartArg` is `null`
        public Builder setFinalPeriodStart(final FinalPeriodStart finalPeriodStartArg) {
            this.finalPeriodStart = Objects.requireNonNull(finalPeriodStartArg, "finalPeriodStart");
            return this;
        }

        /// Sets accrued interest to be counted by the coupon's own day count.
        ///
        /// @return this builder
        public Builder setAccrualByCouponDayCount() {
            this.accrual = Accrual.COUPON_DAY_COUNT;
            this.accrualDayCount = null;
            return this;
        }

        /// Sets accrued interest to be the fraction of the coupon period elapsed, (A/E)&middot;(R/M).
        ///
        /// @return this builder
        public Builder setAccrualByCouponPeriodFraction() {
            this.accrual = Accrual.COUPON_PERIOD_FRACTION;
            this.accrualDayCount = null;
            return this;
        }

        /// Sets accrued interest to be counted by a day count.
        ///
        /// @param dayCount the accrual day count
        /// @return this builder
        /// @throws NullPointerException if `dayCount` is `null`
        public Builder setAccrualDayCount(final DayCount dayCount) {
            this.accrualDayCount = Objects.requireNonNull(dayCount, "dayCount");
            this.accrual = Accrual.ACCRUAL_DAY_COUNT;
            return this;
        }

        /// Sets the date a cash flow is discounted to.
        ///
        /// @param discountToArg the date discounted to
        /// @return this builder
        /// @throws NullPointerException if `discountToArg` is `null`
        public Builder setDiscountTo(final DiscountTo discountToArg) {
            this.discountTo = Objects.requireNonNull(discountToArg, "discountTo");
            return this;
        }

        /// Sets the days after the trade date before notice of a call may be given, ahead of an option's notice days.
        ///
        /// @param noticeAfterTradeDaysArg the days of notice after trade
        /// @return this builder
        /// @throws IllegalArgumentException if `noticeAfterTradeDaysArg` is negative
        public Builder setNoticeAfterTradeDays(final int noticeAfterTradeDaysArg) {
            if (noticeAfterTradeDaysArg < 0) {
                throw new IllegalArgumentException(
                    "noticeAfterTradeDays must not be negative: " + noticeAfterTradeDaysArg);
            }
            this.noticeAfterTradeDays = noticeAfterTradeDaysArg;
            return this;
        }

        /// Sets the yield basis of an interest-at-maturity bond with none given.
        ///
        /// @param basis the interest-at-maturity basis
        /// @return this builder
        /// @throws NullPointerException if `basis` is `null`
        public Builder setInterestAtMaturityBasis(final YieldBasisRule basis) {
            this.interestAtMaturityBasis = Objects.requireNonNull(basis, "basis");
            return this;
        }

        /// Removes the interest-at-maturity basis, so that such a bond takes the market's default yield basis.
        ///
        /// @return this builder
        public Builder clearInterestAtMaturityBasis() {
            this.interestAtMaturityBasis = null;
            return this;
        }

        /// Sets the compounding of an interest-at-maturity bond's accrual where the caller gives none.
        ///
        /// @param compounding the accrual compounding
        /// @return this builder
        /// @throws NullPointerException if `compounding` is `null`
        public Builder setInterestAtMaturityAccrualCompounding(final Compounding compounding) {
            this.interestAtMaturityAccrualCompounding = Objects.requireNonNull(compounding, "compounding");
            return this;
        }

        /// Removes the interest-at-maturity accrual compounding, so that such a bond's accrual compounds by the
        /// market's default coupon basis.
        ///
        /// @return this builder
        public Builder clearInterestAtMaturityAccrualCompounding() {
            this.interestAtMaturityAccrualCompounding = null;
            return this;
        }

        /// Sets how the market's zero-coupon bonds get their yield basis.
        ///
        /// @param zeroCouponConventionArg the zero-coupon convention
        /// @return this builder
        /// @throws NullPointerException if `zeroCouponConventionArg` is `null`
        public Builder setZeroCouponConvention(final ZeroCouponConvention zeroCouponConventionArg) {
            this.zeroCouponConvention = Objects.requireNonNull(zeroCouponConventionArg, "zeroCouponConvention");
            return this;
        }

        /// Sets the yield solver's accuracy, evaluations and bounds.
        ///
        /// @param solverConfig the solver configuration
        /// @return this builder
        /// @throws NullPointerException if `solverConfig` is `null`
        public Builder setYieldSolverConfig(final SolverConfig solverConfig) {
            this.yieldSolverConfig = Objects.requireNonNull(solverConfig, "solverConfig");
            return this;
        }

        /// Removes the yield solver configuration: a yield is then solved with the default yield solver (the
        /// description of [MarketConvention] gives it), and a closed-form yield is not bounded.
        ///
        /// @return this builder
        public Builder clearYieldSolverConfig() {
            this.yieldSolverConfig = null;
            return this;
        }

        /// Builds the convention.
        ///
        /// @return the convention
        public MarketConvention build() {
            return new MarketConvention(this);
        }
    }
}
