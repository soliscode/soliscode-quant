/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.Scenario;

/// The index ratios of a leg: the level of a day over the base (F-002 design section 2.4). Under the ratchet the base
/// is the highest level among the terms' own and those of the coupons before.
///
/// A ratio that reads a projection of [AssumedPath] is not rounded, as the UK Debt Management Office leaves its
/// estimates.
///
/// @param terms   the indexation.
/// @param coupons the dates of the leg's coupons, in order, for the ratchet, or none without it.
record IndexRatio(IndexationTerms terms, List<CouponDates> coupons) {

    static IndexRatio of(final IndexationTerms terms, final CashflowSchedule realCashflows) {
        return new IndexRatio(terms, isRatchet(terms) ? realCashflows.stream()
                .filter(InterestPayment.class::isInstance)
                .map(cashflow -> new CouponDates(cashflow.getScheduledDate(), dateOf(terms, cashflow)))
                .sorted(Comparator.comparing(CouponDates::scheduled)).toList() : List.of());
    }

    static boolean isRatchet(final IndexationTerms terms) {
        return terms.floor() == DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET;
    }

    /// The date that a cash flow's ratio is taken on.
    static LocalDate dateOf(final IndexationTerms terms, final Cashflow cashflow) {
        return terms.indexDate() == IndexDate.PAYMENT ? cashflow.getDate() : cashflow.getScheduledDate();
    }

    /// The ratio of one of the leg's cash flows. A coupon's own level is not in its base.
    double ofCashflow(final Cashflow cashflow, final Scenario scenario) {
        final IndexPath path = path(scenario);
        return ratio(path, dateOf(terms, cashflow), terms.reference()::level,
                base(path, cashflow.getScheduledDate().minusDays(1)));
    }

    /// The ratio of a payment that starts nothing on a day, such as an exercise's: a coupon on it is in the base.
    double ofPayment(final LocalDate date, final Scenario scenario) {
        final IndexPath path = path(scenario);
        return ratio(path, date, terms.reference()::level, base(path, date));
    }

    double ofSettlement(final LocalDate date, final Scenario scenario) {
        final IndexPath path = path(scenario);
        return ratio(path, date, terms.reference()::settlementLevel, base(path, date));
    }

    /// The ratio of the interest accrued to a day on a coupon whose own ratio is taken on a date.
    double ofAccrued(final LocalDate settleDate, final LocalDate couponDate, final Scenario scenario) {
        final LocalDate date = terms.reference().accrualDate(settleDate, couponDate);
        if (date.equals(settleDate)) {
            return ofSettlement(settleDate, scenario);
        }
        final IndexPath path = path(scenario);
        return ratio(path, date, terms.reference()::level, base(path, settleDate));
    }

    private IndexPath path(final Scenario scenario) {
        return scenario.requireFactor(terms.index());
    }

    private double ratio(final IndexPath path, final LocalDate date, final LevelRule rule, final double base) {
        final double level = level(path, date, rule);
        final double ratio = isProjected(path, date, rule) || isBaseProjected(path) ? level / base
                : IndexLevels.ratio(level, base, terms.rounding().ratio());
        if (!isLevel(ratio)) {
            throw new IllegalArgumentException("rounding: the ratio of " + date + ", " + level + " over " + base
                    + ", is " + ratio + " once rounded, and must be positive and finite");
        }
        return ratio;
    }

    /// A day's level, refused where a caller's own reference gives one that is no level: a floor would hide it.
    private double level(final IndexPath path, final LocalDate date, final LevelRule rule) {
        final double level = given(path, date, rule);
        if (!isLevel(level)) {
            throw new IllegalArgumentException("reference: the level of " + date + " must be positive and finite: "
                    + level);
        }
        return level;
    }

    private static boolean isLevel(final double level) {
        return level > 0.0 && Double.isFinite(level);
    }

    /// The level that the reference gives a day, rounded unless the path assumed projects it.
    private double given(final IndexPath path, final LocalDate date, final LevelRule rule) {
        return rule.level(path, date, isProjected(path, date, rule) ? IndexRounding.NONE : terms.rounding());
    }

    private static boolean isProjected(final IndexPath path, final LocalDate date, final LevelRule rule) {
        return path instanceof AssumedPath
                && !PublishedOnly.suffices(path, known -> rule.level(known, date, IndexRounding.NONE));
    }

    private boolean isBaseProjected(final IndexPath path) {
        return terms.base() instanceof IndexBase.ReferenceDate given
                && isProjected(path, given.date(), terms.reference()::level);
    }

    /// The level of the base's date, which nothing can be measured from if it is rounded to nothing.
    private double baseLevel(final IndexPath path, final LocalDate date) {
        final double level = given(path, date, terms.reference()::level);
        if (!isLevel(level)) {
            throw new IllegalArgumentException("base: the level of " + date + " is " + level
                    + " once rounded, and must be positive and finite");
        }
        return level;
    }

    /// The base for a day: the terms', or under the ratchet the highest of the coupons scheduled up to a date. A
    /// coupon is the seller's from its scheduled date, and so is the rise it pays, on whichever day it is paid.
    private double base(final IndexPath path, final LocalDate last) {
        double base = switch (terms.base()) {
            case IndexBase.Level given -> given.level();
            case IndexBase.ReferenceDate given -> baseLevel(path, given.date());
        };
        for (final CouponDates coupon : coupons) {
            if (coupon.scheduled().isAfter(last)) {
                break;
            }
            base = Math.max(base, level(path, coupon.index(), terms.reference()::level));
        }
        return base;
    }

    /// The dates of a coupon.
    ///
    /// @param scheduled the date it is scheduled for, from which a buyer does not receive it.
    /// @param index     the date that its ratio is taken on.
    record CouponDates(LocalDate scheduled, LocalDate index) {
    }

    /// Which level of the index applies to a day.
    @FunctionalInterface
    private interface LevelRule {

        double level(IndexPath index, LocalDate date, IndexRounding rounding);
    }
}
