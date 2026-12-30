/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.function.DoubleSupplier;

import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The cashflow that results from the payment of a coupon based upon a fixed coupon rate.
 * <p>
 * Its amount is the notional times its rate's basis's accrual factor over f, the coupon's fraction by its
 * {@link AmountRule} (F-006 design sections 3.3 and 10.1), which a bond gives it when it builds it. The coupon so
 * follows its coupon rate basis's compounding:
 * <ul>
 *   <li>{@code SIMPLE} pays R&middot;f, with no compounding inside the period: "annual coupon rate x number of days
 *   accrued/number of days in year" (ICMA Rule 251.1). The US markets' coupon bases are {@code SIMPLE}.</li>
 *   <li>{@code PERIODIC} at frequency M pays (1 + R/M)<sup>M&middot;f</sup> &minus; 1, as in the imported code. That
 *   is R/M where f = 1/M exactly, and differs wherever f &ne; 1/M. A 5% semiannual coupon from 1 July 2023 to 1
 *   January 2024 on Actual/Actual (ISDA), {@link com.soliscode.quant.rate.InterestRateBases#DEFAULT}, has f = 184/365
 *   and pays 100&middot;(1.025<sup>2&middot;184/365</sup> &minus; 1) = 2.520805 per 100, in place of the simple
 *   5 &times; 184/365 = 2.520548.</li>
 *   <li>{@code CONTINUOUS} pays e<sup>R&middot;f</sup> &minus; 1.</li>
 * </ul>
 * The amount rule gives f:
 * <ul>
 *   <li>{@link AmountRule#DAY_COUNT}, the default: the period's fraction by the day count of the rate's basis,
 *   measured against its reference period.</li>
 *   <li>{@link AmountRule#COUPON_PERIODS}, the markets that measure time in coupon periods: 1/M for a regular period
 *   of the schedule, M = 12 / the period's months, so a simple coupon pays exactly R/M (*Standard Securities
 *   Calculation Methods* and MSRB Rule G-33(b)(i)(B), whose coupon is "100 &middot; R/M"; FINRA Rule 11620(b)); for
 *   an odd period, a short or long stub, its fraction by the coupon's accrual day count, or by a day count of its own
 *   where one is given: prorated by the
 *   coupon-period measure under SSCM ("100&middot;(C/f)&middot;(days in odd period / E)", and across each
 *   quasi-coupon period of a long one), days / 360 under 30/360 (the MSRB's 1982 letter on securities dated on the
 *   15th of a month). A coupon of a date range, which is not a period of a schedule, takes f by its day count as
 *   under the default.</li>
 *   <li>{@link AmountRule#COMPOUNDED}, a single payment of the interest accrued over a date range, such as an
 *   interest-at-maturity bond's (F-006 design section 3.3): f is the period's fraction by the rate's day count, as
 *   under the default (for a 5% rate compounded annually over three years of 30/360, 15.7625 per 100; on a
 *   {@code SIMPLE} basis MSRB Rule G-33(b)(i)(A)'s (DIR/B)&middot;R&middot;100).</li>
 * </ul>
 * The amount is found once, when the coupon is constructed, so a day count that cannot measure the coupon's period
 * refuses it then.
 * <p>
 * Its accrued interest at a date is a straight line over the period, as the imported coupon's was. With no accrual
 * day count of its own it is the amount times the share of the period accrued by the amount's day count, so that
 * it reaches the amount at the end of the period; under {@link AmountRule#COMPOUNDED}, the notional times the
 * accrual factor from the start of the period to the date. With an accrual day count given, it is the simple
 * accrual R&middot;f<sub>acc</sub>(d), f<sub>acc</sub> that day count's fraction from the start of the period,
 * scaled by the amount over the simple one, accrualFactor(R, f) / (R&middot;f), or 1 where R&middot;f is zero. Under
 * {@code SIMPLE} the scale is 1: (A/E)&middot;(R/M) under the coupon-period measure, R &times; days / 360 under
 * 30/360 (MSRB Rule G-33(a): "Rate &times; Par &times; days / days in year").
 * <p>
 * Every constructor finds the amount's fraction once, reading {@link #getPeriodFraction()}; a subclass that
 * overrides it is called during construction, before its own fields are set.
 * @author evanbergstrom
 * @since 1.0.0
 * @see Cashflow
 */
public class FixedCoupon extends AbstractCoupon<FixedRate> implements FixedInterestPayment {

    private static final int MONTHS_IN_YEAR = 12;

    private final AmountRule amountRule;

    /** The coupon's fraction f by its amount rule. */
    private final double fraction;

    /** The amount over the simple one, accrualFactor(R, f) / (R&middot;f), or 1 where R&middot;f is zero. */
    private final double compoundingScale;

    /**
     * How a fixed coupon's amount is found, as the class description says.
     */
    public enum AmountRule {

        /** The rate times the period's fraction by the rate's day count. */
        DAY_COUNT,

        /** A regular period pays the rate over M; an odd one the rate times its fraction by a day count. */
        COUPON_PERIODS,

        /** The rate's basis's accrual factor over the period, compounding included. */
        COMPOUNDED
    }

    /**
     * Construct a fixed coupon payment for a schedule period.
     * @param accrualRate  The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period       The period over which the coupon interest accrues.
     */
    public FixedCoupon(final FixedRate accrualRate, final SchedulePeriod period) {
        this(accrualRate, period, Optional.empty());
    }

    /**
     * Construct a fixed coupon payment for a schedule period with an optional ex-coupon date.
     * @param accrualRate  The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period       The period over which the coupon interest accrues.
     * @param exCouponDate The ex-coupon date if there is one.
     */
    public FixedCoupon(final FixedRate accrualRate, final SchedulePeriod period,
            final Optional<LocalDate> exCouponDate) {
        super(accrualRate, period, exCouponDate);
        this.amountRule = AmountRule.DAY_COUNT;
        this.fraction = amountFraction();
        this.compoundingScale = compoundingScale(getAccrualRate().getAnnualRate() * fraction);
    }

    /**
     * Construct a fixed coupon payment for a schedule period with an optional ex-coupon date, the day count its
     * accrued interest is counted by, and the rule for its amount.
     * @param accrualRate     The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period          The period over which the coupon interest accrues.
     * @param exCouponDate    The ex-coupon date if there is one.
     * @param accrualDayCount The day count of the coupon's accrual.
     * @param amountRuleArg   The rule for the coupon's amount.
     * @throws NullPointerException if {@code accrualDayCount} or {@code amountRuleArg} is {@code null}.
     */
    public FixedCoupon(final FixedRate accrualRate, final SchedulePeriod period,
            final Optional<LocalDate> exCouponDate, final DayCount accrualDayCount, final AmountRule amountRuleArg) {
        this(accrualRate, period, exCouponDate, accrualDayCount, amountRuleArg, accrualDayCount);
    }

    /**
     * Construct a fixed coupon payment for a schedule period with an optional ex-coupon date, the day count its
     * accrued interest is counted by, the rule for its amount, and the day count of the amount of an odd period.
     * @param accrualRate     The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period          The period over which the coupon interest accrues.
     * @param exCouponDate    The ex-coupon date if there is one.
     * @param accrualDayCount The day count of the coupon's accrual.
     * @param amountRuleArg   The rule for the coupon's amount.
     * @param oddDayCount     The day count of the amount of an odd period under {@link AmountRule#COUPON_PERIODS};
     *                        no other rule reads it.
     * @throws NullPointerException if {@code accrualDayCount}, {@code amountRuleArg} or {@code oddDayCount} is
     *                              {@code null}.
     */
    public FixedCoupon(final FixedRate accrualRate, final SchedulePeriod period,
            final Optional<LocalDate> exCouponDate, final DayCount accrualDayCount, final AmountRule amountRuleArg,
            final DayCount oddDayCount) {
        super(accrualRate, period, exCouponDate, accrualDayCount);
        this.amountRule = Objects.requireNonNull(amountRuleArg, "amountRule");
        Objects.requireNonNull(oddDayCount, "oddDayCount");
        this.fraction = amountFraction(() -> oddDayCount.yearFraction(period.getStartDate(), period.getEndDate(),
                period.getRefStartDate(), period.getRefEndDate(), period.getEndDate()));
        this.compoundingScale = compoundingScale(getAccrualRate().getAnnualRate() * fraction);
    }

    /**
     * Construct a fixed coupon payment for a schedule period with an optional ex-coupon date and the rule for its
     * amount. Its accrued interest is its own, by the day count of its rate.
     * @param accrualRate     The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period          The period over which the coupon interest accrues.
     * @param exCouponDate    The ex-coupon date if there is one.
     * @param amountRuleArg   The rule for the coupon's amount.
     * @throws NullPointerException if {@code amountRuleArg} is {@code null}.
     */
    public FixedCoupon(final FixedRate accrualRate, final SchedulePeriod period,
            final Optional<LocalDate> exCouponDate, final AmountRule amountRuleArg) {
        super(accrualRate, period, exCouponDate);
        this.amountRule = Objects.requireNonNull(amountRuleArg, "amountRule");
        this.fraction = amountFraction();
        this.compoundingScale = compoundingScale(getAccrualRate().getAnnualRate() * fraction);
    }

    /**
     * Construct a fixed coupon payment for a date range.
     * @param accrualRate   The rate that the coupon interest accrues (i.e. coupon rate).
     * @param startDate     The start date for the coupon period.
     * @param endDate       The end date for the coupon period.
     */
    public FixedCoupon(final FixedRate accrualRate, final LocalDate startDate, final LocalDate endDate) {
        super(accrualRate, startDate, endDate, Optional.empty());
        this.amountRule = AmountRule.DAY_COUNT;
        this.fraction = amountFraction();
        this.compoundingScale = compoundingScale(getAccrualRate().getAnnualRate() * fraction);
    }

    /**
     * Construct a fixed coupon payment for a date range with the day count its accrued interest is counted by. Its
     * amount follows the rate's basis over the period's fraction by the rate's day count.
     * @param accrualRate     The rate that the coupon interest accrues (i.e. coupon rate).
     * @param startDate       The start date for the coupon period.
     * @param endDate         The end date for the coupon period.
     * @param accrualDayCount The day count of the coupon's accrual.
     * @throws NullPointerException if {@code accrualDayCount} is {@code null}.
     */
    public FixedCoupon(final FixedRate accrualRate, final LocalDate startDate, final LocalDate endDate,
            final DayCount accrualDayCount) {
        super(accrualRate, startDate, endDate, Optional.empty(), accrualDayCount);
        this.amountRule = AmountRule.DAY_COUNT;
        this.fraction = amountFraction();
        this.compoundingScale = compoundingScale(getAccrualRate().getAnnualRate() * fraction);
    }

    /**
     * Construct a fixed coupon payment for a date range whose amount follows a rule, such as
     * {@link AmountRule#COMPOUNDED} for the single payment of an interest-at-maturity bond.
     * @param accrualRate   The rate that the coupon interest accrues (i.e. coupon rate).
     * @param startDate     The start date for the coupon period.
     * @param endDate       The end date for the coupon period.
     * @param amountRuleArg The rule for the coupon's amount.
     * @throws NullPointerException if {@code amountRuleArg} is {@code null}.
     */
    public FixedCoupon(final FixedRate accrualRate, final LocalDate startDate, final LocalDate endDate,
            final AmountRule amountRuleArg) {
        super(accrualRate, startDate, endDate, Optional.empty());
        this.amountRule = Objects.requireNonNull(amountRuleArg, "amountRule");
        this.fraction = amountFraction();
        this.compoundingScale = compoundingScale(getAccrualRate().getAnnualRate() * fraction);
    }

    /**
     * Construct a fixed coupon payment for a date range whose amount follows a rule, paid on a date of its own: the
     * end date adjusted to a business day, as an interest-at-maturity bond's single payment is (F-006 design section
     * 11.1). It accrues between the start and end dates, and its scheduled date is the end date.
     * @param accrualRate   The rate that the coupon interest accrues (i.e. coupon rate).
     * @param startDate     The start date for the coupon period.
     * @param endDate       The end date for the coupon period.
     * @param paymentDate   The date the coupon is paid.
     * @param amountRuleArg The rule for the coupon's amount.
     * @throws NullPointerException if {@code paymentDate} or {@code amountRuleArg} is {@code null}.
     */
    public FixedCoupon(final FixedRate accrualRate, final LocalDate startDate, final LocalDate endDate,
            final LocalDate paymentDate, final AmountRule amountRuleArg) {
        super(accrualRate, startDate, endDate, paymentDate, Optional.empty());
        this.amountRule = Objects.requireNonNull(amountRuleArg, "amountRule");
        this.fraction = amountFraction();
        this.compoundingScale = compoundingScale(getAccrualRate().getAnnualRate() * fraction);
    }

    /**
     * The rule the coupon's amount follows.
     * @return The amount rule.
     */
    public final AmountRule getAmountRule() {
        return amountRule;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Fixed interest payments do not depend on the market scenario, so the {@code Scenario} parameter will be
     * ignored.
     * <p>
     * The coupon is the notional times the rate's basis's accrual factor over the coupon's fraction by its
     * {@link AmountRule}, as the class description says.
     */
    @Override
    public final double getCashAmount(final double notional) {
        return notional * getAccrualRate().getAnnualRate() * fraction * compoundingScale;
    }

    /**
     * {@inheritDoc}
     * <p>
     * As the class description says: the amount times the share of the period accrued, or, with an accrual day count
     * of its own, the simple accrual by that day count scaled by the amount over the simple one; zero before the
     * period starts or after it ends.
     */
    @Override
    public final double accruedInterest(final LocalDate settleDate, final double notional) {
        if (amountRule == AmountRule.COMPOUNDED && !hasOwnAccrualDayCount()) {
            return notional * compoundedFraction(accruedPeriodFraction(settleDate) * getPeriodFraction());
        }
        if (!hasOwnAccrualDayCount()) {
            return getCashAmount(notional) * accruedPeriodFraction(settleDate);
        }
        if (settleDate.isBefore(getAccrualStartDate()) || settleDate.isAfter(getAccrualEndDate())) {
            return 0.0;
        }
        return notional * getAccrualRate().getAnnualRate() * accrualFraction(settleDate) * compoundingScale;
    }

    // The interest per unit of notional over a number of years of the rate's basis, compounding included.
    private double compoundedFraction(final double years) {
        return getAccrualRate().getBasis().accrualFactor(getAccrualRate().getAnnualRate(), years);
    }

    // The coupon's fraction f by its amount rule.
    private double amountFraction() {
        return amountFraction(() -> accrualFraction(getAccrualEndDate()));
    }

    private double amountFraction(final DoubleSupplier oddFraction) {
        if (amountRule == AmountRule.COUPON_PERIODS) {
            if (isRegular() && getPeriodMonths() >= 1) {
                return getPeriodMonths() / (double) MONTHS_IN_YEAR;
            }
            return oddFraction.getAsDouble();
        }
        return getPeriodFraction();
    }

    // accrualFactor(R, f) / (R·f), one formula whatever the compounding: exactly 1 under SIMPLE, whose accrual factor
    // is R·f (F-006 design section 10.1); 1 where R·f is zero.
    private double compoundingScale(final double simpleAmount) {
        if (simpleAmount == 0.0) {
            return 1.0;
        }
        return compoundedFraction(fraction) / simpleAmount;
    }
}
