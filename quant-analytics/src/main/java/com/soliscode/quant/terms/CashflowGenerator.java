/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Supplier;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.pricing.PerpetualTail;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Dates;
import com.soliscode.quant.time.calendar.YearNotCoveredException;

/// Turns a leg into cash flows, for every instrument (F-002 requirements R-04, design section 3). It makes each
/// segment's periods, asks the segment's [CouponTerms] for the coupon of each and the leg's [PrincipalTerms] for the
/// repayments, and never looks at which implementation it has.
///
/// The cash flows have the sign of the leg's notional, whichever its [Side].
public final class CashflowGenerator {

    /// How far the repayments may be from the notional, as a part of it.
    static final double NOTIONAL_TOLERANCE = 1e-9;

    private CashflowGenerator() {
    }

    /// Makes the cash flows of a leg.
    ///
    /// @param leg the leg.
    /// @return the cash flows.
    /// @throws NullPointerException if `leg` is `null`.
    public static LegCashflows generate(final Leg leg) {
        return generate(Objects.requireNonNull(leg, "leg"), List.of());
    }

    /// Makes the cash flows of a bond. They are its leg's, but that those of a perpetual leg run far enough past the
    /// last date of the bond's options, which the leg does not know.
    ///
    /// @param terms the bond's terms.
    /// @return the cash flows.
    /// @throws NullPointerException if `terms` is `null`.
    public static LegCashflows generate(final BondTerms terms) {
        Objects.requireNonNull(terms, "terms");
        return generate(terms.leg(), terms.options());
    }

    /// Makes the cash flows of a leg with the options given on it.
    static LegCashflows generate(final Leg leg, final List<EmbeddedOption> options) {
        final LegCashflows real = leg.maturity() instanceof Maturity.Dated maturity
                ? generate(leg.notional(), leg.startDate(), maturity.date(), leg.coupons(), leg.principal())
                : perpetual(leg.notional(), leg.startDate(), leg.coupons(), leg.principal(), options);
        return leg.indexation().map(indexation -> Indexed.of(real, indexation)).orElse(real);
    }

    /// Refuses parts of a perpetual leg that make no cash flows together.
    static void checkPerpetual(final double notional, final LocalDate startDate, final List<CouponSegment> segments,
            final PrincipalTerms principal) {
        perpetual(notional, startDate, segments, principal, List.of());
    }

    private static LegCashflows perpetual(final double notional, final LocalDate startDate,
            final List<CouponSegment> segments, final PrincipalTerms principal, final List<EmbeddedOption> options) {
        if (principal.repaysNotional() && !principal.repaysOnlyAtMaturity()) {
            throw new IllegalArgumentException("principal: a perpetual leg has no maturity to repay its notional by: "
                    + principal);
        }
        final PerpetualDates dates = PerpetualDates.of(startDate, segments, options);
        return generate(notional, startDate, dates.horizon(), dates.segments(), principal,
                OptionalInt.of(dates.couponsPerCycle()));
    }

    /// Refuses parts of a leg that make no cash flows together.
    static void check(final double notional, final LocalDate startDate, final LocalDate maturityDate,
            final List<CouponSegment> segments, final PrincipalTerms principal) {
        generate(notional, startDate, maturityDate, segments, principal);
    }

    private static LegCashflows generate(final double notional, final LocalDate startDate,
            final LocalDate maturityDate, final List<CouponSegment> segments, final PrincipalTerms principal) {
        return generate(notional, startDate, maturityDate, segments, principal, OptionalInt.empty());
    }

    /// Makes the cash flows to the maturity, or for a perpetual leg to its horizon, with the number of coupons that
    /// repeat after it.
    private static LegCashflows generate(final double notional, final LocalDate startDate,
            final LocalDate maturityDate, final List<CouponSegment> segments, final PrincipalTerms principal,
            final OptionalInt couponsPerCycle) {
        final List<SegmentDates> dates = new ArrayList<>(segments.size());
        int coupons = 0;
        for (int i = 0; i < segments.size(); i++) {
            final Optional<LocalDate> next = i + 1 < segments.size()
                    ? Optional.of(segments.get(i + 1).startDate()) : Optional.empty();
            final boolean startIsPaid = i > 0 && !dates.getLast().periods().isEmpty();
            final SegmentDates segment = SegmentDates.of(segments.get(i), next, maturityDate, startIsPaid);
            dates.add(segment);
            coupons += segment.periods().size();
        }

        final List<Cashflow> cashflows = new ArrayList<>(coupons + 1);
        final List<InterestPayment> interest = new ArrayList<>(coupons);
        final List<CouponPeriod> periods = new ArrayList<>(coupons);
        LocalDate accruedTo = startDate;
        for (final SegmentDates segment : dates) {
            if (segment.periods().isEmpty() && segment.end().isAfter(accruedTo)) {
                // Nothing accrues over the segment, so the next coupon starts at its end.
                accruedTo = segment.end();
            }
            for (final SchedulePeriod scheduled : segment.periods()) {
                final ScheduleTerms schedule = segment.segment().schedule();
                final SchedulePeriod accrual = accrualPeriod(scheduled, schedule, accruedTo);
                accruedTo = accrual.getEndDate();
                final CouponPeriod period = new CouponPeriod(scheduled, accrual, exCoupon(scheduled, accrual, schedule),
                        segment.regularDates(), periods.isEmpty(),
                        couponsPerCycle.isEmpty() && periods.size() == coupons - 1);
                periods.add(period);
                interest.add(coupon(segment.segment(), period, notional, startDate));
            }
        }

        cashflows.addAll(interest);

        final ScheduleTerms last = segments.getLast().schedule();
        final PrincipalPeriods principalPeriods = new PrincipalPeriods(notional, periods, interest,
                maturityDate, accruedTo, last.redemptionAdjustment().adjust(maturityDate, last.calendar()));
        if (couponsPerCycle.isEmpty() || !principal.repaysNotional()) {
            cashflows.addAll(repayments(principal, principalPeriods));
        }
        if (cashflows.isEmpty()) {
            throw new IllegalArgumentException("principal: a leg without coupons must repay its notional, or it pays "
                    + "nothing");
        }
        return new LegCashflows(CashflowSchedule.of(cashflows, notional), periods, regularDates(dates),
                principalPeriods.redemptionDate(), couponsPerCycle.isEmpty() ? Optional.empty()
                        : Optional.of(tail(periods, couponsPerCycle.getAsInt())), Optional.empty());
    }

    /// The regular dates of the segments, in order, each once.
    private static List<LocalDate> regularDates(final List<SegmentDates> segments) {
        final List<LocalDate> regularDates = new ArrayList<>();
        for (final SegmentDates segment : segments) {
            for (final LocalDate date : segment.regularDates()) {
                if (regularDates.isEmpty() || regularDates.getLast().isBefore(date)) {
                    regularDates.add(date);
                }
            }
        }
        return regularDates;
    }

    /// The tail after the coupons of a perpetual leg, by the dates they are scheduled on.
    private static PerpetualTail tail(final List<CouponPeriod> periods, final int couponsPerCycle) {
        return new PerpetualTail(periods.get(periods.size() - couponsPerCycle).accrual().getStartDate(),
                periods.getLast().accrual().getEndDate());
    }

    /// The period a coupon accrues over, from where the coupon before it stopped, with the date it is paid.
    private static SchedulePeriod accrualPeriod(final SchedulePeriod scheduled, final ScheduleTerms schedule,
            final LocalDate start) {
        final LocalDate adjustedEnd = scheduled.getAdjustedEndDate();
        final LocalDate end = schedule.interestFollowsAdjustment() ? adjustedEnd : scheduled.getEndDate();
        final LocalDate paymentDate = schedule.paymentLag() == 0 ? adjustedEnd
                : schedule.calendar().plusBusinessDays(adjustedEnd, schedule.paymentLag());
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("interestFollowsAdjustment: the coupon period from "
                    + scheduled.getStartDate() + " to " + scheduled.getEndDate()
                    + " has no days left once its dates are adjusted, to " + start + " and " + end);
        }
        // A regular period is its own reference period, and a stub keeps its own but for an end the two share.
        final boolean regular = scheduled.isRegular();
        final LocalDate refStart = regular || scheduled.getRefStartDate().equals(scheduled.getStartDate())
                ? start : scheduled.getRefStartDate();
        final LocalDate refEnd = regular || scheduled.getRefEndDate().equals(scheduled.getEndDate())
                ? end : scheduled.getRefEndDate();
        if (!refStart.isBefore(refEnd)) {
            throw new IllegalArgumentException("interestFollowsAdjustment: the reference period of the coupon from "
                    + scheduled.getStartDate() + " to " + scheduled.getEndDate()
                    + " has no days left once its dates are adjusted, to " + refStart + " and " + refEnd);
        }
        return new SchedulePeriod(start, end, scheduled.getAdjustedStartDate(), paymentDate, refStart, refEnd,
                scheduled.getLength());
    }

    private static Optional<ExCoupon> exCoupon(final SchedulePeriod scheduled, final SchedulePeriod accrual,
            final ScheduleTerms schedule) {
        final Optional<ExCoupon> exCoupon = schedule.exCoupon()
                .map(rule -> rule.exCoupon(scheduled.getEndDate(), accrual.getAdjustedEndDate()));
        exCoupon.ifPresent(ex -> {
            if (!ex.firstWithout().isAfter(accrual.getStartDate())) {
                throw new IllegalArgumentException("exCoupon: the coupon scheduled on " + scheduled.getEndDate()
                        + " is ex-coupon from " + ex.firstWithout() + ", which must be after its interest starts, on "
                        + accrual.getStartDate());
            }
            // From the end of its accrual a coupon is the seller's, whatever its ex-coupon date. Days on which nothing
            // settles make no difference.
            final LocalDate end = accrual.getEndDate();
            if (end.isBefore(ex.firstWithout())
                    && schedule.calendar().nextBusinessDateIfHoliday(end).isBefore(ex.firstWithout())) {
                throw new IllegalArgumentException("exCoupon: the coupon scheduled on " + scheduled.getEndDate()
                        + " is ex-coupon from " + ex.firstWithout() + ", after its interest ends, on " + end
                        + ", from when the buyer does not get it");
            }
        });
        return exCoupon;
    }

    private static InterestPayment coupon(final CouponSegment segment, final CouponPeriod period,
            final double notional, final LocalDate legStart) {
        final InterestPayment coupon = Objects.requireNonNull(segment.coupon().coupon(period), "coupon");
        final LocalDate scheduled = period.accrual().getEndDate();
        if (!coupon.getScheduledDate().equals(scheduled) || !coupon.getDate().equals(period.paymentDate())) {
            throw new IllegalArgumentException("coupon: the coupon scheduled on " + scheduled + " and paid on "
                    + period.paymentDate() + " was made for " + coupon.getScheduledDate() + " and "
                    + coupon.getDate());
        }
        // A full first coupon accrues from before the leg starts. No other may leave its period, or a day would be
        // counted twice or not at all, or a time without coupons would have interest.
        final LocalDate start = period.accrual().getStartDate();
        final LocalDate from = coupon.getAccrualStartDate();
        final boolean mayStartEarlier = period.first() && segment.startDate().equals(legStart);
        if (mayStartEarlier ? from.isAfter(start) : !from.equals(start)) {
            throw new IllegalArgumentException("coupon: the coupon scheduled on " + scheduled + " accrues from " + from
                    + ", and its period from " + start);
        }
        // A caller's own interest payment may keep its scheduled date apart from the end of its accrual.
        if (!coupon.getAccrualEndDate().equals(scheduled)) {
            throw new IllegalArgumentException("coupon: the coupon scheduled on " + scheduled + " accrues to "
                    + coupon.getAccrualEndDate());
        }
        final Optional<LocalDate> exCouponDate = coupon.hasExCouponDate()
                ? Optional.of(coupon.getExCouponDate()) : Optional.empty();
        if (!exCouponDate.equals(period.exCouponDate())) {
            throw new IllegalArgumentException("coupon: the coupon scheduled on " + scheduled
                    + " does not have the ex-coupon date of its period, " + period.exCouponDate());
        }
        if (coupon.isCertain() && !Double.isFinite(coupon.getCashAmount(Scenario.empty(), notional))) {
            throw new IllegalArgumentException("coupon: the coupon scheduled on " + scheduled
                    + " has no finite amount: " + coupon.getCashAmount(Scenario.empty(), notional));
        }
        return coupon;
    }

    /// The principal payments, checked: certain, on the leg's dates, and redeeming the notional and no more.
    private static List<PrincipalPayment> repayments(final PrincipalTerms principal, final PrincipalPeriods periods) {
        final List<PrincipalPayment> payments = List.copyOf(principal.payments(periods));
        if (!principal.repaysNotional()) {
            if (!payments.isEmpty()) {
                throw new IllegalArgumentException("principal: a notional that is not repaid has " + payments.size()
                        + " payments");
            }
            return payments;
        }
        final Map<LocalDate, Set<LocalDate>> paymentDates = paymentDates(periods);
        final double tolerance = NOTIONAL_TOLERANCE * Math.abs(periods.notional());
        double left = periods.notional();
        // The engine's order: by scheduled date, and those of one date as they are paid.
        for (final PrincipalPayment payment : payments.stream()
                .sorted(Comparator.comparing(Cashflow::getScheduledDate).thenComparing(Cashflow::getDate)).toList()) {
            checkDates(payment, paymentDates);
            left -= redeemed(payment, left, tolerance, Math.signum(periods.notional()));
        }
        if (Math.abs(left) > tolerance) {
            throw new IllegalArgumentException("principal: the payments leave " + left + " of the notional "
                    + periods.notional());
        }
        return payments;
    }

    /// The dates a repayment may be paid on, by the date it is scheduled on.
    private static Map<LocalDate, Set<LocalDate>> paymentDates(final PrincipalPeriods periods) {
        final Map<LocalDate, Set<LocalDate>> paymentDates = new HashMap<>();
        for (final CouponPeriod period : periods.couponPeriods()) {
            // At the maturity a repayment is paid on the redemption's date, not the last coupon's.
            if (!period.scheduled().getEndDate().equals(periods.maturityDate())) {
                paymentDates.computeIfAbsent(period.accrual().getEndDate(), date -> new HashSet<>())
                        .add(period.paymentDate());
            }
        }
        paymentDates.computeIfAbsent(periods.redemptionDate(), date -> new HashSet<>())
                .add(periods.redemptionPaymentDate());
        return paymentDates;
    }

    /// Refuses a repayment that is uncertain, or is not on the dates of the leg.
    private static void checkDates(final PrincipalPayment payment,
            final Map<LocalDate, Set<LocalDate>> paymentDates) {
        final LocalDate date = payment.getScheduledDate();
        if (payment.isUncertain()) {
            throw new IllegalArgumentException("principal: the payment on " + date
                    + " depends on the market, and principal must be known when the terms are made");
        }
        final Set<LocalDate> paidOn = paymentDates.getOrDefault(date, Set.of());
        if (paidOn.isEmpty()) {
            throw new IllegalArgumentException("principal: " + date + " is neither a coupon date nor the maturity");
        }
        if (!paidOn.contains(payment.getDate())) {
            throw new IllegalArgumentException("principal: the payment scheduled on " + date + " is paid on "
                    + payment.getDate() + ", not on " + paidOn.stream().sorted().toList());
        }
    }

    /// What a repayment redeems of the notional left, refused where that is less than nothing or more than there is, or
    /// where it pays no finite amount. A negative notional is repaid by negative amounts.
    private static double redeemed(final PrincipalPayment payment, final double left, final double tolerance,
            final double sign) {
        final double redeemed = payment.getNotionalAmount(Scenario.empty(), left);
        if (!(sign * redeemed >= -tolerance && sign * redeemed <= sign * left + tolerance)) {
            throw new IllegalArgumentException("principal: the payment on " + payment.getScheduledDate() + " redeems "
                    + redeemed + " of the " + left + " that is left");
        }
        final double paid = payment.getCashAmount(Scenario.empty(), left);
        if (!Double.isFinite(paid)) {
            throw new IllegalArgumentException("principal: the payment on " + payment.getScheduledDate()
                    + " has no finite amount: " + paid);
        }
        return redeemed;
    }

    /// A segment, the periods it asks for coupons for, and the starts and ends of its regular ones.
    ///
    /// @param segment      the segment.
    /// @param end          the start of the next segment, or the maturity.
    /// @param periods      the periods.
    /// @param regularDates the dates.
    private record SegmentDates(CouponSegment segment, LocalDate end, List<SchedulePeriod> periods,
            List<LocalDate> regularDates) {

        static SegmentDates of(final CouponSegment segment, final Optional<LocalDate> nextStart,
                final LocalDate maturityDate, final boolean startIsPaid) {
            final List<SchedulePeriod> periods = switch (segment.coupon().timing()) {
                case PERIODIC -> periodic(segment, nextStart, maturityDate, startIsPaid);
                case AT_MATURITY -> scheduled(segment, maturityDate,
                        () -> List.of(whole(segment, nextStart.orElse(maturityDate), startIsPaid)));
                case NONE -> List.of();
            };
            segment.schedule().exCoupon().ifPresent(rule -> checkReplacements(rule, periods));
            final List<LocalDate> regularDates = new ArrayList<>(periods.size() + 1);
            if (segment.coupon().timing() == CouponTiming.PERIODIC) {
                for (final SchedulePeriod period : periods) {
                    if (period.isRegular()) {
                        if (regularDates.isEmpty()) {
                            regularDates.add(period.getStartDate());
                        }
                        regularDates.add(period.getEndDate());
                    }
                }
            }
            return new SegmentDates(segment, nextStart.orElse(maturityDate), periods, List.copyOf(regularDates));
        }

        /// The periods of the segment's schedule run to the maturity, up to the start of the next segment. Only those
        /// kept are adjusted, since the segment's calendar need not cover the years after them; nor is a start on which
        /// no coupon before the segment is paid, which may be in a year before those the calendar covers.
        private static List<SchedulePeriod> periodic(final CouponSegment segment, final Optional<LocalDate> nextStart,
                final LocalDate maturityDate, final boolean startIsPaid) {
            final List<SchedulePeriod> toMaturity = scheduled(segment, maturityDate,
                    () -> unadjusted(segment, maturityDate));
            final List<SchedulePeriod> kept = nextStart.map(next -> upTo(next, toMaturity, segment))
                    .orElse(toMaturity);
            return scheduled(segment, maturityDate,
                    () -> kept.stream().map(period -> adjusted(period, segment.schedule(),
                            startIsPaid || !period.getStartDate().equals(segment.startDate()))).toList());
        }

        private static List<SchedulePeriod> upTo(final LocalDate nextStart, final List<SchedulePeriod> periods,
                final CouponSegment segment) {
            for (int i = 0; i < periods.size(); i++) {
                if (periods.get(i).getEndDate().equals(nextStart)) {
                    return periods.subList(0, i + 1);
                }
            }
            throw new IllegalArgumentException("coupons: the segment from " + nextStart
                    + " does not start on a period end of the one before it, from " + segment.startDate());
        }

        /// Returns a part of a segment's schedule, or refuses it, naming the schedule. A year that a calendar does not
        /// cover is refused as it is.
        private static List<SchedulePeriod> scheduled(final CouponSegment segment, final LocalDate maturityDate,
                final Supplier<List<SchedulePeriod>> part) {
            try {
                return part.get();
            } catch (final YearNotCoveredException e) {
                throw e;
            } catch (final IllegalArgumentException e) {
                throw new IllegalArgumentException("schedule: the segment from " + segment.startDate() + " to "
                        + maturityDate + ": " + e.getMessage(), e);
            }
        }

        private static List<SchedulePeriod> unadjusted(final CouponSegment segment, final LocalDate maturityDate) {
            return segment.schedule().schedule(segment.startDate(), maturityDate).getPeriods();
        }

        /// A period with its dates adjusted. A start on which no coupon is paid stays as it is, unless the end is moved
        /// back before it, as that of a period over one weekend can be: the period is then empty once adjusted.
        private static SchedulePeriod adjusted(final SchedulePeriod period, final ScheduleTerms terms,
                final boolean startIsPaid) {
            final LocalDate end = terms.couponAdjustment().adjust(period.getEndDate(), terms.calendar());
            final LocalDate start = startIsPaid
                    ? terms.couponAdjustment().adjust(period.getStartDate(), terms.calendar())
                    : Dates.min(period.getStartDate(), end);
            return new SchedulePeriod(period.getStartDate(), period.getEndDate(), start, end,
                    period.getRefStartDate(), period.getRefEndDate(), period.getLength());
        }

        /// The one period of a segment that pays its interest at its end. Its start is adjusted where a coupon before
        /// the segment is paid on it. No amount or payment reads that date, so in a year that the calendar does not
        /// cover it stays as it is.
        private static SchedulePeriod whole(final CouponSegment segment, final LocalDate end,
                final boolean startIsPaid) {
            final LocalDate start = segment.startDate();
            final SchedulePeriod period = new SchedulePeriod(start, end, start, end, start, end,
                    PeriodLength.REGULAR);
            try {
                return adjusted(period, segment.schedule(), startIsPaid);
            } catch (final YearNotCoveredException e) {
                // The end's year must be covered: this throws again where it is not.
                return adjusted(period, segment.schedule(), false);
            }
        }

        private static void checkReplacements(final ExCouponRule rule, final List<SchedulePeriod> periods) {
            if (rule.replacements().isEmpty()) {
                return;
            }
            final Set<LocalDate> unknown = new HashSet<>(rule.replacements().keySet());
            periods.forEach(period -> unknown.remove(period.getEndDate()));
            if (!unknown.isEmpty()) {
                throw new IllegalArgumentException("exCoupon: no coupon is scheduled on "
                        + unknown.stream().sorted().toList() + ", which replacements names");
            }
        }
    }
}
