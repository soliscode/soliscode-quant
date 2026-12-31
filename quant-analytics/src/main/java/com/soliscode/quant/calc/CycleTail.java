/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

import com.soliscode.quant.calc.CompiledCashflows.Discounting;

/// What follows the last cash flow of a perpetual stream: the cash flows of its last cycle, repeated without end (F-002
/// design section 6). [CompiledCashflows] adds it to the walk, and its slots are that walk's: the last two are the
/// cycle's start and end.
///
/// It is immutable, and its value and slope allocate nothing.
final class CycleTail {

    // The smallest discount factor that is differentiated.
    private static final double SMALLEST_FACTOR = 1e-150;
    // The growth over a cycle, less 1, below which a tail whose payments net to nothing is read from three points
    // above, and what it grows by from one of them to the next. The parabola's error is about the cube of that, 1e-10,
    // and nearer the edge the closed form's second derivative has no digits left.
    private static final double NEAR_EDGE = 5e-4;
    // The first step tried to that point, and the last.
    private static final double FIRST_STEP = 1e-9;
    private static final double LAST_STEP = 1.0;
    // How near nothing the payments net to, for each unit of their size.
    private static final double NETS_TO_NOTHING = 2e-10;

    // The cash flows of the cycle, by slot, and the amounts of every slot that has one.
    private final int[] flows;
    private final double[] amounts;
    // The slot of the cycle's end; its start is the one before.
    private final int end;
    private final double sign;
    // Whether any of them pays something: a coupon may step to 0 for good.
    private final boolean pays;

    /// Makes a tail over a compiled walk's arrays, which it does not copy.
    ///
    /// @param flowsArg   the slots of the cycle's cash flows.
    /// @param amountsArg the amount of each slot's cash flow.
    /// @param endArg     the slot of the cycle's end.
    /// @param signArg    the notional's sign.
    CycleTail(final int[] flowsArg, final double[] amountsArg, final int endArg, final double signArg) {
        this.flows = flowsArg;
        this.amounts = amountsArg;
        this.end = endArg;
        this.sign = signArg;
        boolean any = false;
        for (final int i : flowsArg) {
            any |= amountsArg[i] != 0.0;
        }
        this.pays = any;
    }

    /// Whether a discount factor is too small for its derivatives, which go through its reciprocal, to be in the range
    /// of a `double`.
    static boolean isNegligible(final double factor) {
        return Math.abs(factor) < SMALLEST_FACTOR;
    }

    /// Whether a value of the variable is in the discounting's domain over the whole cycle: a curve's rate may be in it
    /// on one date and not on another.
    boolean isInDomain(final Discounting discounting, final double x) {
        boolean inDomain = discounting.isInDomain(end, x) && discounting.isInDomain(end - 1, x);
        for (int i = 0; inDomain && i < flows.length; i++) {
            inDomain = discounting.isInDomain(flows[i], x);
        }
        return inDomain;
    }

    /// The tail's present value: C/(g - 1), with C the present value of the cycle's cash flows and g the growth over
    /// it, or infinity with C's sign where g is not above 1. A cycle that pays nothing has a tail worth nothing at any
    /// yield.
    ///
    /// It is on the bond's stream: settlement is before the cycle, so it is never in the final period.
    double value(final Discounting discounting, final double x) {
        if (isWorthless(discounting, x)) {
            return 0.0;
        }
        final double atStart = discounting.discountFactor(end - 1, false, x);
        final double atEnd = discounting.discountFactor(end, false, x);
        if (!(atEnd > 0.0 && atStart > atEnd) || !isInDomain(discounting, x)) {
            return withoutEnd(discounting, x);
        }
        final double step = edgeStep(discounting, x);
        if (step > 0.0) {
            return atEnd * extrapolated(relativeTail(discounting, x + step),
                    relativeTail(discounting, x + 2.0 * step), relativeTail(discounting, x + 3.0 * step));
        }
        // 1/(g - 1), without forming g, whose difference from 1 may be small.
        return cycleValue(discounting, x) * (atEnd / (atStart - atEnd));
    }

    /// The step to the points above a value of the variable that the tail is read from there, or 0 where the closed
    /// form gives it. Where the payments of a cycle net to nothing, C and g - 1 both go to 0 at the edge of the finite
    /// values, and their quotient, which has a limit, is lost to rounding. The tail relative to the cycle's end is
    /// smooth there, so it is extrapolated by a parabola from three points at which the quotient has its digits. The
    /// error is of the order of the cube of the growth from one to the next.
    private double edgeStep(final Discounting discounting, final double x) {
        final double growth = growth(discounting, x);
        if (!pays || growth >= NEAR_EDGE) {
            return 0.0;
        }
        double step = FIRST_STEP;
        while (growth(discounting, x + step) - growth < NEAR_EDGE) {
            step *= 2.0;
            if (step > LAST_STEP) {
                return 0.0;
            }
        }
        // The growth is all but linear so near the edge.
        step *= NEAR_EDGE / (growth(discounting, x + step) - growth);
        final double first = relativeTail(discounting, x + step);
        final double second = relativeTail(discounting, x + 2.0 * step);
        final double third = relativeTail(discounting, x + 3.0 * step);
        // What the payments are worth at x, less what they would be worth if they netted to nothing at the edge.
        final double net = extrapolated(first * growth(discounting, x + step),
                second * growth(discounting, x + 2.0 * step), third * growth(discounting, x + 3.0 * step))
                - extrapolated(first, second, third) * growth;
        double size = 0.0;
        for (final int i : flows) {
            size += Math.abs(amounts[i]);
        }
        return Math.abs(net) <= NETS_TO_NOTHING * size ? step : 0.0;
    }

    /// The growth over the cycle, less 1.
    private double growth(final Discounting discounting, final double x) {
        final double atEnd = discounting.discountFactor(end, false, x);
        return (discounting.discountFactor(end - 1, false, x) - atEnd) / atEnd;
    }

    /// The tail by its closed form, relative to the discount factor of the cycle's end.
    private double relativeTail(final Discounting discounting, final double x) {
        return cycleValue(discounting, x)
                / (discounting.discountFactor(end - 1, false, x) - discounting.discountFactor(end, false, x));
    }

    /// The value at 0 of the parabola through values at 1, 2 and 3.
    private static double extrapolated(final double first, final double second, final double third) {
        return 3.0 * (first - second) + third;
    }

    /// The slope at 0 of the parabola through values at 1, 2 and 3.
    private static double extrapolatedSlope(final double first, final double second, final double third) {
        return 0.5 * (8.0 * second - 5.0 * first - 3.0 * third);
    }

    /// The sum of a cycle's payments repeated without end and not discounted away: infinite with the sign of their
    /// present value, which is the notional's or, for negative coupons, the other. Where the factors give no value, or
    /// one of 0, the sign is that of the amounts' sum, and where that is 0 too, the notional's, since such a sum has no
    /// limit.
    private double withoutEnd(final Discounting discounting, final double x) {
        double each = isInDomain(discounting, x) ? cycleValue(discounting, x) : 0.0;
        if (each == 0.0 || !Double.isFinite(each)) {
            each = 0.0;
            for (final int i : flows) {
                each += amounts[i];
            }
        }
        return Math.copySign(Double.POSITIVE_INFINITY, each == 0.0 ? sign : each);
    }

    /// Whether the tail is worth nothing at a value of the variable, and near it: its cycle pays nothing, or the rate
    /// is so high that nothing after the cycle is worth anything.
    private boolean isWorthless(final Discounting discounting, final double x) {
        // Outside the domain a factor of 0 is an overflow, and says nothing of what the payments are worth.
        return !pays || (discounting.discountFactor(end, false, x) == 0.0
                && discounting.discountFactor(end - 1, false, x) >= 0.0 && isInDomain(discounting, x));
    }

    /// The derivative of the tail's present value, given that value: 0 where it is infinite or nothing is left of it.
    double slope(final Discounting discounting, final double x, final double value) {
        if (Double.isInfinite(value) || isWorthless(discounting, x)) {
            return 0.0;
        }
        final double atStart = discounting.discountFactor(end - 1, false, x);
        final double atEnd = discounting.discountFactor(end, false, x);
        final double step = edgeStep(discounting, x);
        if (step > 0.0) {
            return discounting.discountFactorDerivative(end, false, x) * (value / atEnd)
                    + atEnd / step * extrapolatedSlope(relativeTail(discounting, x + step),
                            relativeTail(discounting, x + 2.0 * step), relativeTail(discounting, x + 3.0 * step));
        }
        double slope = 0.0;
        for (final int i : flows) {
            slope += discounting.discountFactorDerivative(i, false, x) * amounts[i];
        }
        final double repeats = atEnd / (atStart - atEnd);
        final double growthSlope = (discounting.discountFactorDerivative(end - 1, false, x)
                - atStart / atEnd * discounting.discountFactorDerivative(end, false, x)) / atEnd;
        return repeats * (slope - value * growthSlope);
    }

    /// The present value of the cycle's cash flows.
    private double cycleValue(final Discounting discounting, final double x) {
        double value = 0.0;
        for (final int i : flows) {
            value += discounting.discountFactor(i, false, x) * amounts[i];
        }
        return value;
    }

    /// The tail as a `DerivativeStructure`, at a point where it has a finite value.
    DerivativeStructure value(final Discounting discounting, final DerivativeStructure x) {
        final double step = edgeStep(discounting, x.getValue());
        if (step > 0.0) {
            return nearEdge(discounting, x, step);
        }
        // The factors are taken relative to the cycle's start: a small one's reciprocal has derivatives out of range.
        if (!pays || isNegligible(discounting.discountFactor(end, false, x.getValue()))) {
            return x.getFactory().constant(0.0);
        }
        final double scale = 1.0 / discounting.discountFactor(end - 1, false, x.getValue());
        DerivativeStructure value = x.getFactory().constant(0.0);
        for (final int i : flows) {
            value = value.add(discounting.discountFactor(i, false, x).multiply(amounts[i]));
        }
        final DerivativeStructure atEnd = discounting.discountFactor(end, false, x).multiply(scale);
        final DerivativeStructure atStart = discounting.discountFactor(end - 1, false, x).multiply(scale);
        return value.multiply(atEnd).divide(atStart.subtract(atEnd));
    }

    /// The tail near the edge of the finite values, as [#edgeStep] says: the parabola, times the end's factor.
    private DerivativeStructure nearEdge(final Discounting discounting, final DerivativeStructure x,
            final double step) {
        final double first = relativeTail(discounting, x.getValue() + step);
        final double second = relativeTail(discounting, x.getValue() + 2.0 * step);
        final double third = relativeTail(discounting, x.getValue() + 3.0 * step);
        final DerivativeStructure steps = x.subtract(x.getValue()).divide(step);
        return steps.multiply(0.5 * (first - 2.0 * second + third))
                .add(extrapolatedSlope(first, second, third)).multiply(steps)
                .add(extrapolated(first, second, third))
                .multiply(discounting.discountFactor(end, false, x));
    }
}
