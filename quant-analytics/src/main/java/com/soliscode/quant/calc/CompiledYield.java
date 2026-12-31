/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.calc.CompiledCashflows.Discounting;
import com.soliscode.quant.calc.CompiledCashflows.Scratch;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.InterestRateBasis;

/// A yield on a compiled walk ([CompiledCashflows]): the present value from a yield, and the yield from a present
/// value, solved on the compiled form or, where one payment is left and no option can be exercised before it, in
/// closed form (F-006 design section 10.4). `CashflowYieldCalculations`, `DiscountBondYieldCalculations` and the
/// engine's primitive path all solve through it, so that they are one solve (F-001 design section 14.1).
///
/// It is immutable, and safe to share between threads; a solve's scratch is the caller's.
public final class CompiledYield {

    private final CompiledCashflows compiled;
    private final Discounting discounting;
    private final @Nullable String refusal;
    private final @Nullable InterestRateBasis closedFormBasis;
    private final double closedFormAmount;
    private final double closedFormYears;
    private final boolean closedFormNeedsPositive;

    private CompiledYield(final CompiledCashflows compiledArg, final Discounting discountingArg,
            final @Nullable String refusalArg, final @Nullable InterestRateBasis closedFormBasisArg,
            final double closedFormAmountArg, final double closedFormYearsArg,
            final boolean closedFormNeedsPositiveArg) {
        this.compiled = compiledArg;
        this.discounting = discountingArg;
        this.refusal = refusalArg;
        this.closedFormBasis = closedFormBasisArg;
        this.closedFormAmount = closedFormAmountArg;
        this.closedFormYears = closedFormYearsArg;
        this.closedFormNeedsPositive = closedFormNeedsPositiveArg;
    }

    /// The yield of a cash-flow schedule's compiled walk, as `CashflowYieldCalculations` solves it. A yield from a
    /// present value is refused where no cash flow remains (#54). The closed form applies where the present value is
    /// positive, every cash flow the walk keeps is discounted to one date T, no option has an exercise date in
    /// (settlement, T], the walk discounts them with one of the two bases alone (read from the walk itself, valued
    /// with a factor of one on one stream and zero on the other), and their amount and the basis's year fraction to T
    /// are positive.
    ///
    /// @param compiled         the compiled walk.
    /// @param options          the embedded options it was compiled with.
    /// @param tradeDate        the trade date it was compiled with.
    /// @param optionConvention the option convention it was compiled with.
    /// @param yieldBasis       the yield basis.
    /// @param finalBasis       the basis of a stream whose final period holds settlement.
    /// @return the compiled yield.
    /// @throws NullPointerException if an argument is `null`.
    public static CompiledYield coupon(final CompiledCashflows compiled, final List<EmbeddedOption> options,
            final LocalDate tradeDate, final OptionConvention optionConvention, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis) {
        final Discounting discounting = compiled.yieldDiscounting(yieldBasis, finalBasis);
        final LocalDate settleDate = compiled.getSettleDate();
        if (compiled.getCashflowCount() == 0) {
            return new CompiledYield(compiled, discounting,
                    CashflowCalculations.noCashflowRemains(settleDate, "a yield").getMessage(), null, 0.0, 0.0,
                    true);
        }

        if (compiled.isPerpetual()) {
            // What is left is never one payment, though one date may come before the tail.
            return solvedOnly(compiled, discounting);
        }
        final LocalDate payDate = compiled.getSlotDate(0);
        for (int i = 1; i < compiled.getCashflowCount(); i++) {
            if (!compiled.getSlotDate(i).isEqual(payDate)) {
                return solvedOnly(compiled, discounting);
            }
        }
        // No exercise date in the walk, T included: the test of DiscountBondYieldCalculations.
        final boolean exercisable = EmbeddedOption.remainingEvaluations(Objects.requireNonNull(options, "options"),
                tradeDate, optionConvention).stream()
                .anyMatch(e -> e.getDate().isAfter(settleDate) && !e.getDate().isAfter(payDate));
        if (exercisable) {
            return solvedOnly(compiled, discounting);
        }

        // The basis the walk discounts the payment with: its amount under each discount function alone.
        final double amountOnBond = compiled.presentValue(CompiledCashflows.constantDiscounting(1.0, 0.0), 0.0);
        final double amountOnFinal = compiled.presentValue(CompiledCashflows.constantDiscounting(0.0, 1.0), 0.0);
        final InterestRateBasis basis;
        final double amount;
        if (amountOnBond != 0.0 && amountOnFinal == 0.0) {
            basis = yieldBasis;
            amount = amountOnBond;
        } else if (amountOnBond == 0.0 && amountOnFinal != 0.0) {
            basis = finalBasis;
            amount = amountOnFinal;
        } else {
            return solvedOnly(compiled, discounting);
        }
        final double years = basis.getDayCount().yearFraction(settleDate, payDate);
        if (!(compiled.getSign() * amount > 0.0) || !(years > 0.0)) {
            return solvedOnly(compiled, discounting);
        }
        return new CompiledYield(compiled, discounting, null, basis, amount, years, true);
    }

    /// The yield of a discount bond's compiled walk ([CompiledCashflows#compileDiscountBond]), as
    /// `DiscountBondYieldCalculations` solves it. A yield is refused where settlement is on or after the scheduled
    /// maturity (#54). The closed form applies where no exercise date is in the walk and the maturity stream's basis
    /// has time from settlement to the date discounted to: the implied rate of the redemption's amount over the present
    /// value.
    ///
    /// @param compiled   the compiled walk.
    /// @param scheduled  the redemption's scheduled date, the maturity.
    /// @param discounted the date it is discounted to.
    /// @param amount     the amount the redemption pays, the notional at par.
    /// @param yieldBasis the yield basis.
    /// @param finalBasis the basis of a stream whose final period holds settlement.
    /// @return the compiled yield.
    /// @throws NullPointerException if an argument is `null`.
    public static CompiledYield discountBond(final CompiledCashflows compiled, final LocalDate scheduled,
            final LocalDate discounted, final double amount, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis) {
        final Discounting discounting = compiled.yieldDiscounting(yieldBasis, finalBasis);
        final LocalDate settleDate = compiled.getSettleDate();
        if (!settleDate.isBefore(scheduled)) {
            // The redemption scheduled on the settlement date is the seller's, so none remains to solve for (#54).
            return new CompiledYield(compiled, discounting, "settleDate: " + settleDate
                    + " is on or after the maturity date " + scheduled
                    + ", so no cash flow remains to solve a yield for", null, 0.0, 0.0, false);
        }
        final InterestRateBasis maturityBasis = compiled.isMaturityOnFinalPeriod() ? finalBasis : yieldBasis;
        // The closed form needs time to the date discounted to; a payment moved to or before settlement is solved
        // for, as one payment left is (F-006 design 10.4 and 11.2).
        final double years = maturityBasis.getDayCount().yearFraction(settleDate, discounted);
        if (compiled.getExerciseCount() == 0 && years > 0.0) {
            return new CompiledYield(compiled, discounting, null, maturityBasis, amount, years, false);
        }
        return solvedOnly(compiled, discounting);
    }

    private static CompiledYield solvedOnly(final CompiledCashflows compiled, final Discounting discounting) {
        return new CompiledYield(compiled, discounting, null, null, 0.0, 0.0, true);
    }

    /// Returns the compiled walk.
    ///
    /// @return the compiled walk.
    public CompiledCashflows getCompiled() {
        return compiled;
    }

    /// Returns the yield's discounting on the compiled walk.
    ///
    /// @return the discounting.
    public Discounting getDiscounting() {
        return discounting;
    }

    /// Returns the present value at settlement from a yield.
    ///
    /// @param yield the yield.
    /// @return the present value.
    public double presentValue(final double yield) {
        return compiled.presentValue(discounting, yield);
    }

    /// Returns the yield that gives a present value: in closed form where it applies, otherwise solved on the
    /// compiled form within the configuration's accuracies, evaluations and bounds. A closed-form yield is checked
    /// against the bounds only where `boundClosedForm` is set, as a configuration the caller or the market gave
    /// bounds it (F-006 design 3.7 and 10.4).
    ///
    /// @param presentValue    the present value.
    /// @param config          the solver's configuration.
    /// @param boundClosedForm whether a closed-form yield is refused outside the configuration's bounds.
    /// @param scratch         the solve's scratch, which the caller does not share with a solve on another thread.
    /// @return the yield.
    /// @throws IllegalArgumentException if no cash flow remains to solve a yield for (#54).
    /// @throws SolverException if the solve does not converge, or a bounded closed-form yield is outside the bounds.
    public double yieldFromPresentValue(final double presentValue, final SolverConfig config,
            final boolean boundClosedForm, final Scratch scratch) {
        refuseIfNothingRemains();
        return closedFormApplies(presentValue) ? closedFormYield(presentValue, config, boundClosedForm)
                : compiled.solve(discounting, "yield", presentValue, config, scratch);
    }

    /// Returns the yield that gives a present value, as [#yieldFromPresentValue(double, SolverConfig, boolean,
    /// Scratch)] does, as the engine's primitive path solves: with the method resolved by the caller, so that a solve
    /// allocates nothing, and by `BRENT` where the compounding has no closed-form derivative (F-001 design section
    /// 14.1).
    ///
    /// @param presentValue    the present value.
    /// @param config          the solver's configuration; its method is not read.
    /// @param method          the method.
    /// @param boundClosedForm whether a closed-form yield is refused outside the configuration's bounds.
    /// @param scratch         the solve's scratch, which the caller does not share with a solve on another thread.
    /// @return the yield.
    /// @throws IllegalArgumentException if no cash flow remains to solve a yield for (#54).
    /// @throws SolverException if the solve does not converge, or a bounded closed-form yield is outside the bounds.
    public double yieldFromPresentValue(final double presentValue, final SolverConfig config,
            final SolverMethod method, final boolean boundClosedForm, final Scratch scratch) {
        refuseIfNothingRemains();
        return closedFormApplies(presentValue) ? closedFormYield(presentValue, config, boundClosedForm)
                : compiled.solve(discounting, "yield", presentValue, config, method, scratch);
    }

    /// Refuses a yield where no cash flow remains to solve one for (#54), as [#yieldFromPresentValue] does.
    ///
    /// @throws IllegalArgumentException if no cash flow remains.
    public void requireRemaining() {
        refuseIfNothingRemains();
    }

    private void refuseIfNothingRemains() {
        if (refusal != null) {
            throw new IllegalArgumentException(refusal);
        }
    }

    /// Whether the closed form applies to a present value: where one payment is left, and the present value is
    /// positive, or negative as the notional is, where the coupon walk's closed form asks it to be.
    private boolean closedFormApplies(final double presentValue) {
        return closedFormBasis != null && (!closedFormNeedsPositive || compiled.getSign() * presentValue > 0.0);
    }

    /// The closed-form yield, checked against the bounds where asked.
    private double closedFormYield(final double presentValue, final SolverConfig config,
            final boolean boundClosedForm) {
        final InterestRateBasis basis = Objects.requireNonNull(closedFormBasis, "closedFormBasis");
        final double yield = basis.impliedRate(closedFormAmount / presentValue, closedFormYears);
        // The closed form keeps to the bounds of a solver configuration given, as the solver does (F-006 design
        // 10.4 and 3.7); with none given it is returned whatever it is.
        final double min = config.getMinValue();
        final double max = config.getMaxValue();
        if (boundClosedForm && !(yield >= min && yield <= max)) {
            throw new SolverException(SolverException.Reason.NO_BRACKET, "yield", min, max, 0,
                    "the closed-form yield " + yield + " is outside the bounds");
        }
        return yield;
    }
}
