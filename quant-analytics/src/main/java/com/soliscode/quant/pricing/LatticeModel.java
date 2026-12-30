/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;

import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.calc.CashflowOASCalculations.LatticeWalk;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.CurveShift;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.OptionConvention;

/// The lattice model (F-001 requirements R-08, R-16, design sections 6 and 20): F-007's Black–Derman–Toy rate
/// lattice, calibrated to the discount curve and the volatility, with the OAS added to its short rates and the
/// instrument's options exercised at each node by the convention (F-007 requirements R-13 to R-15; Black, Derman and
/// Toy, "A One-Factor Model of Interest Rates and Its Application to Treasury Bond Options", *Financial Analysts
/// Journal* 46(1), 1990, pp. 33–39). Its spread is an OAS; it values options whose exercise depends on rates, and
/// has a volatility.
///
/// The lattice is rooted at settlement (F-007 R-10), or is the one the scenario holds under the curve's lattice
/// symbol (F-007 R-11). A lattice it builds is cached in the request's cache, by the curve's and the volatility's
/// identity, its level dates and its rate basis (R-40).
///
/// Its [Scope] says what it values on the lattice. With [Scope#RATE_DEPENDENT_OPTIONS], the default, an instrument
/// with no option whose exercise depends on rates under the convention is valued on the curve, as
/// [DiscountingModel] values it (F-007 R-22, R-23; D-8), so its OAS is its z-spread. With [Scope#ALL], every
/// instrument is valued on the lattice (F-007 R-24). At zero volatility with [Scope#ALL] the model gives the
/// discounting model's value for a bond with no options or with European, Bermudan or certain ones (F-007 R-16).
public final class LatticeModel implements ValuationModel {

    /// What the lattice model values on the lattice.
    public enum Scope {

        /// An instrument with an option whose exercise depends on rates under the convention is valued on the
        /// lattice, and any other on the curve (F-007 requirements R-22, R-23).
        RATE_DEPENDENT_OPTIONS,

        /// Every instrument is valued on the lattice (F-007 requirements R-24).
        ALL
    }

    private static final LatticeModel RATE_DEPENDENT = new LatticeModel(Scope.RATE_DEPENDENT_OPTIONS, "BDT");
    private static final LatticeModel ALL = new LatticeModel(Scope.ALL, "BDT (all)");

    private final Scope scope;
    private final String name;

    private LatticeModel(final Scope scopeArg, final String nameArg) {
        this.scope = scopeArg;
        this.name = nameArg;
    }

    /// Returns the BDT lattice model with [Scope#RATE_DEPENDENT_OPTIONS].
    ///
    /// @return the model.
    public static LatticeModel bdt() {
        return RATE_DEPENDENT;
    }

    /// Returns the BDT lattice model with a scope.
    ///
    /// @param scope what the model values on the lattice.
    /// @return the model.
    /// @throws NullPointerException naming `scope` if it is null.
    public static LatticeModel bdt(final Scope scope) {
        return switch (Objects.requireNonNull(scope, "scope")) {
            case RATE_DEPENDENT_OPTIONS -> RATE_DEPENDENT;
            case ALL -> ALL;
        };
    }

    /// Returns what the model values on the lattice.
    ///
    /// @return the scope.
    public Scope getScope() {
        return scope;
    }

    /// Returns `"BDT"`, or `"BDT (all)"` with [Scope#ALL].
    ///
    /// @return the name.
    @Override
    public String getName() {
        return name;
    }

    /// Returns [SpreadKind#OAS].
    ///
    /// @return the spread's kind.
    @Override
    public SpreadKind getSpreadKind() {
        return SpreadKind.OAS;
    }

    /// Returns `true`.
    ///
    /// @return `true`.
    @Override
    public boolean valuesRateDependentOptions() {
        return true;
    }

    /// Returns `true`: the lattice's volatility.
    ///
    /// @return `true`.
    @Override
    public boolean hasVolatility() {
        return true;
    }

    /// Prepares the valuation: on the curve, where the scope values the instrument there, else the OAS walk on the
    /// request's lattice, or on one built and cached for it.
    ///
    /// @param request what the model needs.
    /// @return the valuation.
    /// @throws IllegalArgumentException if the request holds neither a lattice nor a volatility, or the lattice does
    ///         not start on the settlement date or reach the last cash flow or exercise date (F-007 R-11).
    /// @throws com.soliscode.quant.model.lattice.LatticeCalibrationException if a level of a lattice built for it
    ///         cannot be calibrated.
    @Override
    public ModelValuation prepare(final ValuationRequest request) {
        final PricingTerms terms = request.getTerms();
        if (valuesOnCurve(terms, request)) {
            return new OnCurve(DiscountingModel.INSTANCE.prepare(request));
        }
        final RateLattice lattice = request.getLattice().orElseGet(() -> buildLattice(request));
        return new Valuation(new Walking(terms, request), lattice);
    }

    @Override
    public ModelValuation prepareShifted(final ValuationRequest shifted, final ModelValuation unshifted,
            final CurveShift shift) {
        if (unshifted instanceof Valuation onLattice) {
            // The lattice is the unshifted one's, held or built, on its own curve shifted.
            return onLattice.shifted(new Walking(shifted.getTerms(), shifted), shift);
        }
        return prepare(shifted);
    }

    /// Whether the scope values these terms on the curve: with [Scope#RATE_DEPENDENT_OPTIONS], terms with no
    /// rate-dependent option under the request's convention.
    private boolean valuesOnCurve(final PricingTerms terms, final ValuationRequest request) {
        return scope == Scope.RATE_DEPENDENT_OPTIONS && !terms.hasRateDependentOptions(request.getOptionConvention());
    }

    /// The lattice rooted at settlement (F-007 R-10), from the request's cache under every input it is built from.
    private static RateLattice buildLattice(final ValuationRequest request) {
        final FactorPath<Double> volatility = request.getVolatility().orElseThrow(() -> new IllegalArgumentException(
                "request: it holds neither a lattice nor a volatility for the lattice model"));
        final ZeroRateCurve curve = request.getCurve();
        final PricingTerms terms = request.getTerms();
        final List<LocalDate> dates = CashflowOASCalculations.latticeDates(terms.getCashflows(),
                request.getTradeDate(), request.getSettleDate(), terms.getOptions(), request.getOptionConvention(),
                request.getScenario());
        final LatticeKey key = new LatticeKey(new IdentityKey(curve), new IdentityKey(volatility), dates,
                BasisKey.of(curve.getBasis()));
        return request.getCache().get(key, RateLattice.class, () -> new RateLattice(dates, curve, volatility));
    }

    @Override
    public String toString() {
        return "LatticeModel[" + scope + "]";
    }

    /// The key of a built lattice (R-40): the curve's and the volatility's identity, the level dates and the rate
    /// basis, which with the curve's day count are what `RateLattice`'s constructor reads. BDT has no other
    /// parameter.
    ///
    /// @param curve      the curve's identity.
    /// @param volatility the volatility's identity.
    /// @param levelDates the level dates.
    /// @param rateBasis  the curve's basis.
    record LatticeKey(IdentityKey curve, IdentityKey volatility, List<LocalDate> levelDates, BasisKey rateBasis) {

        /// Makes the key, with a copy of the dates.
        ///
        /// @param curve      the curve's identity.
        /// @param volatility the volatility's identity.
        /// @param levelDates the level dates.
        /// @param rateBasis  the curve's basis.
        LatticeKey {
            levelDates = List.copyOf(levelDates);
        }
    }

    /// What the OAS walk reads but its lattice: the terms' cash flows and options, the dates, the convention and the
    /// scenario, kept so that a recalibrated lattice is walked as the first was.
    ///
    /// @param terms      the terms.
    /// @param tradeDate  the trade date.
    /// @param settleDate the settlement date.
    /// @param convention the option convention.
    /// @param scenario   the scenario.
    private record Walking(PricingTerms terms, LocalDate tradeDate, LocalDate settleDate,
            OptionConvention convention, Scenario scenario) {

        Walking(final PricingTerms termsArg, final ValuationRequest request) {
            this(termsArg, request.getTradeDate(), request.getSettleDate(), request.getOptionConvention(),
                    request.getScenario());
        }

        LatticeWalk on(final RateLattice lattice) {
            return CashflowOASCalculations.walk(terms.getCashflows(), tradeDate, settleDate, lattice,
                    terms.getOptions(), convention, scenario, date -> terms.exerciseScale(date, scenario));
        }
    }

    /// The valuation on the curve, as the discounting model values it (F-007 R-22, R-23), which depends on no
    /// volatility: a volatility shift leaves it as it is, so its vega is 0 exactly (design section 21.4).
    private static final class OnCurve implements ModelValuation {

        private final ModelValuation discounting;

        OnCurve(final ModelValuation discountingArg) {
            this.discounting = discountingArg;
        }

        @Override
        public double presentValue(final double spread) {
            return discounting.presentValue(spread);
        }

        @Override
        public boolean hasDerivative() {
            return discounting.hasDerivative();
        }

        @Override
        public double presentValue(final double spread, final double[] derivative) {
            return discounting.presentValue(spread, derivative);
        }

        @Override
        public double getAllowedSpread(final double bound) {
            return discounting.getAllowedSpread(bound);
        }

        @Override
        public ModelSensitivity sensitivity(final double spread) {
            return discounting.sensitivity(spread);
        }

        @Override
        public ModelLives lives(final double spread) {
            return discounting.lives(spread);
        }

        @Override
        public ModelValuation withCurveShift(final CurveShift shift) {
            return new OnCurve(discounting.withCurveShift(shift));
        }

        /// Returns this valuation: its value depends on no volatility.
        @Override
        public ModelValuation withVolatilityShift(final double shift) {
            return this;
        }
    }

    /// The valuation: the OAS walk on one lattice, valued at any OAS, and recalibrated by rebuilding the lattice on
    /// its own dates, curve and volatility with the shift (design section 21.4).
    private static final class Valuation implements ModelValuation {

        private static final DSFactory FIRST_ORDER = new DSFactory(1, 1);
        private static final DSFactory SECOND_ORDER = new DSFactory(1, 2);

        private final Walking walking;
        private final RateLattice lattice;
        private final LatticeWalk walk;

        Valuation(final Walking walkingArg, final RateLattice latticeArg) {
            this.walking = walkingArg;
            this.lattice = latticeArg;
            this.walk = walkingArg.on(latticeArg);
        }

        @Override
        public double presentValue(final double spread) {
            return walk.presentValue(spread);
        }

        /// Returns `true`: the walk at a `DerivativeStructure` gives the derivative.
        @Override
        public boolean hasDerivative() {
            return true;
        }

        @Override
        public double presentValue(final double spread, final double[] derivative) {
            final DerivativeStructure pv = walk.presentValue(FIRST_ORDER.variable(0, spread));
            derivative[0] = pv.getPartialDerivative(1);
            return pv.getValue();
        }

        /// The OAS nearest the bound at which every node's rate is in the rate basis's domain (F-007 R-13a).
        @Override
        public double getAllowedSpread(final double bound) {
            return walk.allowedOAS(bound);
        }

        @Override
        public ModelSensitivity sensitivity(final double spread) {
            final DerivativeStructure pv = walk.presentValue(SECOND_ORDER.variable(0, spread));
            return new ModelSensitivity(pv.getValue(), pv.getPartialDerivative(1), pv.getPartialDerivative(2));
        }

        /// The walk's average and maximum life (F-007 R-18).
        @Override
        public ModelLives lives(final double spread) {
            final CashflowOASCalculations.Lives lives = walk.lives(spread);
            return new ModelLives(lives.averageLife(), lives.maximumLife());
        }

        /// A lattice on the same dates and volatility, calibrated to the lattice's curve shifted.
        @Override
        public ModelValuation withCurveShift(final CurveShift shift) {
            return shifted(walking, shift);
        }

        /// The walk of cash flows, these or shifted ones, on the lattice rebuilt on its shifted curve.
        Valuation shifted(final Walking shiftedWalking, final CurveShift shift) {
            requireRebuildable();
            return new Valuation(shiftedWalking, new RateLattice(lattice.getLevelDates(),
                    lattice.getRateCurve().shifted(shift), lattice.getVolatility()));
        }

        /// A lattice on the same dates and curve, with every volatility shifted.
        @Override
        public ModelValuation withVolatilityShift(final double shift) {
            requireRebuildable();
            return new Valuation(walking, new RateLattice(lattice.getLevelDates(), lattice.getRateCurve(),
                    new ShiftedVolatility(lattice.getVolatility(), shift)));
        }

        /// Whether the volatility at each level's date, shifted, is at least 0, as `RateLattice` requires.
        @Override
        public boolean allowsVolatilityShift(final double shift) {
            final FactorPath<Double> volatility = lattice.getVolatility();
            for (final LocalDate date : lattice.getLevelDates()) {
                if (!(volatility.getAtDate(date) + shift >= 0.0)) {
                    return false;
                }
            }
            return true;
        }

        /// A held lattice of a subclass, whose branch probabilities may be its own, is not rebuilt as BDT's.
        private void requireRebuildable() {
            if (lattice.getClass() != RateLattice.class) {
                throw new UnsupportedOperationException("the lattice held, a " + lattice.getClass().getName()
                        + ", cannot be recalibrated as the BDT lattice");
            }
        }
    }

    /// A volatility path with a shift added to it at every date.
    ///
    /// @param base  the path.
    /// @param shift the shift.
    private record ShiftedVolatility(FactorPath<Double> base, double shift) implements FactorPath<Double> {

        @Override
        public Double getAtDate(final LocalDate date) {
            return base.getAtDate(date) + shift;
        }

        @Override
        public boolean isConstant() {
            return base.isConstant();
        }
    }
}
