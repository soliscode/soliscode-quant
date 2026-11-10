package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The cashflow that results from the payment of a coupon based upon a fixed coupon rate.
 * <p>
 * Its amount follows its {@link AmountRule} (F-006 design section 3.3), which a bond gives it from its market's
 * convention when it builds it:
 * <ul>
 *   <li>{@link AmountRule#DAY_COUNT}, the default: the annual rate times the period's fraction by the day count of the
 *   rate's basis, measured against its reference period, with no compounding inside the period (ICMA Rule 251.1,
 *   "annual coupon rate x number of days accrued/number of days in year"). A 5% semiannual coupon from 1 July 2023 to
 *   1 January 2024 on Actual/Actual (ISDA) pays 5 x 184/365 = 2.520548 per 100.</li>
 *   <li>{@link AmountRule#COUPON_PERIODS}, the markets that measure time in coupon periods: a regular period of the
 *   schedule pays exactly the rate over M, M = 12 / the period's months (*Standard Securities Calculation Methods*
 *   and MSRB Rule G-33(b)(i)(B), whose coupon is "100 &middot; R/M"; FINRA Rule 11620(b)); an odd period, a short or
 *   long stub, pays the rate times its fraction by the coupon's accrual day count: prorated by the coupon-period
 *   measure under SSCM ("100&middot;(C/f)&middot;(days in odd period / E)", and across each quasi-coupon period of a
 *   long one), R &times; days / 360 under 30/360 (the MSRB's 1982 letter on securities dated on the 15th of a month).
 *   A coupon of a date range, which is not a period of a schedule, pays by its day count as under the default.</li>
 *   <li>{@link AmountRule#COMPOUNDED}, a single payment of the interest accrued over a date range, such as an
 *   interest-at-maturity bond's (F-006 design section 3.3): the notional times the rate's basis's accrual factor over
 *   the period, compounding included (for a 5% rate compounded annually over three years of 30/360, 15.7625 per 100);
 *   on a {@code SIMPLE} basis it is the rate times the period's fraction, as under the default (MSRB Rule
 *   G-33(b)(i)(A)'s (DIR/B)&middot;R&middot;100).</li>
 * </ul>
 * <p>
 * Its accrued interest at a date: with no accrual day count of its own, the amount times the share of the period
 * accrued by the amount's day count, so that it reaches the amount at the end of the period, as before F-006; under
 * {@link AmountRule#COMPOUNDED}, the notional times the accrual factor from the start of the period to the date. With
 * an accrual day count given, the rate times that day count's fraction from the start of the period:
 * (A/E)&middot;(R/M) under the coupon-period measure, R &times; days / 360 under 30/360 (MSRB Rule G-33(a): "Rate
 * &times; Par &times; days / days in year").
 * @author evanbergstrom
 * @since 1.0.0
 * @see Cashflow
 */
public class FixedCoupon extends AbstractCoupon<FixedRate> implements FixedInterestPayment {

    private static final int MONTHS_IN_YEAR = 12;

    private final AmountRule amountRule;

    /**
     * How a fixed coupon's amount is found, as the class description says.
     */
    public enum AmountRule {

        /** The rate times the period's fraction by the rate's day count. */
        DAY_COUNT,

        /** A regular period pays the rate over M; an odd one the rate times its accrual fraction. */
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
        super(accrualRate, period, exCouponDate, accrualDayCount);
        this.amountRule = Objects.requireNonNull(amountRuleArg, "amountRule");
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
    }

    /**
     * Construct a fixed coupon payment for a date range with the day count its accrued interest is counted by. Its
     * amount is the rate times the period's fraction by the rate's day count.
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
     * The coupon is the annual rate times the period's fraction by its {@link AmountRule}, with no compounding inside
     * the period, or under {@link AmountRule#COMPOUNDED} the accrual factor over the period, as the class description
     * says.
     */
    @Override
    public final double getCashAmount(final double notional) {
        if (amountRule == AmountRule.COMPOUNDED) {
            return notional * compoundedFraction(getPeriodFraction());
        }
        return notional * getAccrualRate().getAnnualRate() * amountFraction();
    }

    /**
     * {@inheritDoc}
     * <p>
     * As the class description says: the amount times the share of the period accrued, or, with an accrual day count
     * of its own, the rate times that day count's fraction; zero before the period starts or after it ends.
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
        return notional * getAccrualRate().getAnnualRate() * accrualFraction(settleDate);
    }

    // The interest per unit of notional over a number of years of the rate's basis, compounding included.
    private double compoundedFraction(final double years) {
        return getAccrualRate().getBasis().accrualFactor(getAccrualRate().getAnnualRate(), years);
    }

    private double amountFraction() {
        if (amountRule == AmountRule.COUPON_PERIODS) {
            if (isRegular() && getPeriodMonths() >= 1) {
                return getPeriodMonths() / (double) MONTHS_IN_YEAR;
            }
            return accrualFraction(getAccrualEndDate());
        }
        return getPeriodFraction();
    }
}
