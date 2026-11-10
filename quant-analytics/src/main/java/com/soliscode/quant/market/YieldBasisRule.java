/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.ActualOverYDayCount;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.IssueDateDayCount;

/// A yield basis that a market convention gives a bond, made from the bond's own dates when the bond is built (F-006
/// design sections 3.3, 3.6 and 4): a day-count rule and a compounding. It is a parameter of a [MarketConvention] (the
/// basis of an interest-at-maturity bond) and of a [ZeroCouponConvention] (the basis of a short-term zero), so that a
/// market for another country is configuration alone (requirements R-22).
///
/// The day-count rules:
/// - [DayCountRule#ACTUAL_OVER_Y]: actual days over y, y fixed from the issue date ([ActualOverYDayCount], 31 CFR
///   Part 356, Appendix B, Section VI.D, for Treasury bills).
/// - [DayCountRule#FROM_ISSUE_DATE]: the bond's day count measured from the issue date ([IssueDateDayCount]), so that
///   a year fraction from settlement is MSRB Rule G-33(b)(i)(A)'s (DIR &minus; A)/B.
/// - [DayCountRule#GIVEN]: a day count given, whatever the bond's dates (Actual/365 Fixed, say).
///
/// Instances are immutable.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class YieldBasisRule {

    private final DayCountRule dayCountRule;
    private final @Nullable DayCount dayCount;
    private final Compounding compounding;

    /// How the rule's day count is made.
    public enum DayCountRule {

        /// Actual days over y from the issue date ([ActualOverYDayCount]).
        ACTUAL_OVER_Y,

        /// The bond's day count measured from the issue date ([IssueDateDayCount]).
        FROM_ISSUE_DATE,

        /// A day count given ([YieldBasisRule#getDayCount()]).
        GIVEN
    }

    private YieldBasisRule(final DayCountRule dayCountRuleArg, final @Nullable DayCount dayCountArg,
            final Compounding compoundingArg) {
        this.dayCountRule = dayCountRuleArg;
        this.dayCount = dayCountArg;
        this.compounding = Objects.requireNonNull(compoundingArg, "compounding");
    }

    /// The rule of actual days over y from the issue date, with a compounding.
    ///
    /// @param compounding the compounding
    /// @return the rule
    /// @throws NullPointerException if `compounding` is `null`
    public static YieldBasisRule actualOverY(final Compounding compounding) {
        return new YieldBasisRule(DayCountRule.ACTUAL_OVER_Y, null, compounding);
    }

    /// The rule of the bond's day count measured from the issue date, with a compounding.
    ///
    /// @param compounding the compounding
    /// @return the rule
    /// @throws NullPointerException if `compounding` is `null`
    public static YieldBasisRule fromIssueDate(final Compounding compounding) {
        return new YieldBasisRule(DayCountRule.FROM_ISSUE_DATE, null, compounding);
    }

    /// The rule of a day count given, with a compounding.
    ///
    /// @param dayCount    the day count
    /// @param compounding the compounding
    /// @return the rule
    /// @throws NullPointerException if an argument is `null`
    public static YieldBasisRule of(final DayCount dayCount, final Compounding compounding) {
        return new YieldBasisRule(DayCountRule.GIVEN, Objects.requireNonNull(dayCount, "dayCount"), compounding);
    }

    /// The yield basis for a bond.
    ///
    /// @param issueDate    the bond's issue (first settlement) date
    /// @param bondDayCount the bond's own day count, which [DayCountRule#FROM_ISSUE_DATE] measures by
    /// @param frequency    the basis's frequency
    /// @return the yield basis
    /// @throws NullPointerException if an argument is `null`
    public InterestRateBasis basisFor(final LocalDate issueDate, final DayCount bondDayCount,
            final Frequency frequency) {
        Objects.requireNonNull(issueDate, "issueDate");
        Objects.requireNonNull(bondDayCount, "bondDayCount");
        Objects.requireNonNull(frequency, "frequency");
        final DayCount basisDayCount = switch (dayCountRule) {
            case ACTUAL_OVER_Y -> new ActualOverYDayCount(issueDate);
            case FROM_ISSUE_DATE -> new IssueDateDayCount(issueDate, bondDayCount);
            case GIVEN -> Objects.requireNonNull(dayCount, "dayCount");
        };
        return new InterestRateBasis(basisDayCount, compounding, frequency);
    }

    /// How the rule's day count is made.
    ///
    /// @return the day-count rule
    public DayCountRule getDayCountRule() {
        return dayCountRule;
    }

    /// The day count given, present exactly when [#getDayCountRule()] is [DayCountRule#GIVEN].
    ///
    /// @return the day count, or empty
    public Optional<DayCount> getDayCount() {
        return Optional.ofNullable(dayCount);
    }

    /// The compounding.
    ///
    /// @return the compounding
    public Compounding getCompounding() {
        return compounding;
    }

    /// Equal when the day-count rule, the day count given and the compounding are.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is an equal rule
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof YieldBasisRule other && dayCountRule == other.dayCountRule
            && Objects.equals(dayCount, other.dayCount) && compounding.equals(other.compounding);
    }

    /// The hash code of the parameters.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return Objects.hash(dayCountRule, dayCount, compounding);
    }

    /// The parameters.
    ///
    /// @return the string
    @Override
    public String toString() {
        return "YieldBasisRule[dayCountRule=" + dayCountRule + (dayCount == null ? "" : " " + dayCount)
            + ", compounding=" + compounding + "]";
    }
}
