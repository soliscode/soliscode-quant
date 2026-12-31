/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.calc.CompiledCashflows.Discounting;
import com.soliscode.quant.model.curve.CurveShift;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/// The discounting model (F-001 requirements R-08, design sections 6 and 19.5): the discount curve, with a z-spread
/// added to its zero rates and the instrument's options applied by the convention at settlement (F-006 design
/// section 2), as `CashflowZSpreadCalculations` values them. Its spread is a z-spread; it values no option whose
/// exercise depends on rates, and has no volatility. So under it an instrument's OAS is its z-spread, where it has no
/// rate-dependent option (R-16).
public final class DiscountingModel implements ValuationModel {

    /// The discounting model.
    public static final DiscountingModel INSTANCE = new DiscountingModel();

    private DiscountingModel() {
    }

    /// Returns `"Discounting"`.
    ///
    /// @return the name.
    @Override
    public String getName() {
        return "Discounting";
    }

    /// Returns [SpreadKind#Z_SPREAD].
    ///
    /// @return the spread's kind.
    @Override
    public SpreadKind getSpreadKind() {
        return SpreadKind.Z_SPREAD;
    }

    /// Returns `false`: the model applies the options by the convention at settlement.
    ///
    /// @return `false`.
    @Override
    public boolean valuesRateDependentOptions() {
        return false;
    }

    /// Returns `false`.
    ///
    /// @return `false`.
    @Override
    public boolean hasVolatility() {
        return false;
    }

    /// Returns `true`: the walk's closed form values it.
    ///
    /// @return `true`.
    @Override
    public boolean valuesPerpetualTail() {
        return true;
    }

    /// Prepares the valuation: the z-spread's compiled walk of the request on its curve.
    ///
    /// @param request what the model needs.
    /// @return the valuation.
    @Override
    public ModelValuation prepare(final ValuationRequest request) {
        final CompiledCashflows compiled = request.spreadCompiled();
        return new Valuation(compiled, compiled.curveDiscounting(request.getCurve()), request.getCurve(),
                request.getSettleDate());
    }

    @Override
    public ModelValuation prepareShifted(final ValuationRequest shifted, final ModelValuation unshifted,
            final CurveShift shift) {
        return prepare(shifted);
    }

    @Override
    public String toString() {
        return "DiscountingModel";
    }

    /// The valuation: the compiled walk's evaluations on the curve's discounting.
    private static final class Valuation implements ModelValuation {

        private static final DSFactory SECOND_ORDER = new DSFactory(1, 2);

        private final CompiledCashflows compiled;
        private final Discounting discounting;
        private final ZeroRateCurve curve;
        private final LocalDate settleDate;

        Valuation(final CompiledCashflows compiledArg, final Discounting discountingArg, final ZeroRateCurve curveArg,
                final LocalDate settleDateArg) {
            this.compiled = compiledArg;
            this.discounting = discountingArg;
            this.curve = curveArg;
            this.settleDate = settleDateArg;
        }

        @Override
        public double presentValue(final double spread) {
            return compiled.presentValue(discounting, spread);
        }

        @Override
        public boolean hasDerivative() {
            return discounting.hasDerivative();
        }

        @Override
        public double presentValue(final double spread, final double[] derivative) {
            return compiled.presentValue(discounting, spread, derivative);
        }

        /// The bound, or for a perpetual instrument with no finite value there, the first spread above it at which it
        /// has one.
        @Override
        public double getAllowedSpread(final double bound) {
            return compiled.lowestFinite(discounting, bound);
        }

        @Override
        public ModelSensitivity sensitivity(final double spread) {
            final DerivativeStructure pv = compiled.derivativeAnalysis(discounting, SECOND_ORDER.variable(0, spread))
                    .getPresentValue();
            return new ModelSensitivity(pv.getValue(), pv.getPartialDerivative(1), pv.getPartialDerivative(2));
        }

        /// The analysis's average life, and as the maximum life the years on the curve's day count from settlement
        /// to the date the walk redeems to, 0 where that is not after settlement (F-007 R-23).
        @Override
        public ModelLives lives(final double spread) {
            final PVAnalysis<Double> analysis = compiled.analysis(discounting, spread);
            if (!analysis.isRedeemed()) {
                throw new UnsupportedOperationException("a perpetual instrument that no option redeems has no life");
            }
            final double maximumLife = Math.max(0.0,
                    curve.getDayCount().yearFraction(settleDate, analysis.getRedemptionDate()));
            return new ModelLives(analysis.getAverageLife(), maximumLife);
        }

        /// The same compiled walk discounted on the shifted curve: the walk's dates and its life day count are the
        /// curve's, which the shift keeps, so nothing is compiled again (R-36).
        @Override
        public ModelValuation withCurveShift(final CurveShift shift) {
            final ZeroRateCurve shifted = curve.shifted(shift);
            return new Valuation(compiled, compiled.curveDiscounting(shifted), shifted, settleDate);
        }
    }
}
