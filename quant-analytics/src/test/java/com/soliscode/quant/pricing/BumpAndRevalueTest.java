/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.CurveShift;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.LatticeCalibrationException;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Bump and revalue (F-001 requirements R-19 to R-21, R-23, R-24a, R-25; design sections 8, 18 and 21): the
/// effective duration, convexity and DV01, the key-rate DV01s and vega, each with the model's spread held and the
/// model recalibrated to the shifted curve or volatility.
///
/// The figures to compare with are worked in the test, independently of the engine:
/// - for F. J. Fabozzi's callable (F-007's fixture, `OASLatticeCallableTest`: a 6.5% four-year annual-pay bond,
///   callable at 100 at the end of years 1 to 3, on a BDT tree of 10% volatility), the four-level trees on the zero
///   curve unshifted and shifted are calibrated here by bisection on the state prices (Hull, the chapters on
///   interest-rate trees; Jamshidian, 1991), and the bond valued on each by backward induction at the OAS held; the
///   unshifted tree reproduces F-007's hand value at 35bp, which checks it;
/// - for option-free bullets, each key rate's DV01 is summed here over the cash flows on the shifted zero rates, and
///   the sum of the key rates is held to R-21's Lagrange bound, computed here from the cash flows.
@DisplayName("Bump and revalue")
class BumpAndRevalueTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final BondMarket MARKET = Markets.DEFAULT_BOND_MARKET;
    private static final double SIGMA = 0.10;

    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    private static final InterestRateBasis CONTINUOUS = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
            CompoundingMethod.CONTINUOUS, Frequency.ANNUAL);
    /// The coupon accrues on a simple basis, so each pays exactly its rate on 100 a year.
    private static final InterestRateBasis SIMPLE_ANNUAL = ANNUAL.withCompounding(CompoundingMethod.SIMPLE);

    /// The zeros bootstrapped from Fabozzi's par yields (`OASLatticeCallableTest`).
    private static final double[] ZEROS = {0.035, 0.04214802573956358794, 0.04735244719241049100,
        0.05270595397335355336};
    /// F-007's hand value of the callable at an OAS of 35bp (`OASLatticeCallableTest.CALLABLE_AT_35`).
    private static final double CALLABLE_AT_35 = 102.2180086347205845684009495187996064501;
    private static final double OAS = 0.0035;

    /// The test's trees against F-007's hand figure: the calibration's accuracy (F-007 design section 7).
    private static final double HAND_TOLERANCE = 1e-8;
    /// The engine's lattice and the test's agree to about 1e-12 per 100 (design section 18): divided by 2·V₀·Δ, under
    /// 1e-10 in the duration.
    private static final double DURATION_TOLERANCE = 1e-10;
    /// The same agreement over a DV01 of about 0.024 per 100 is about 4e-11 relative (design section 21.7).
    private static final double DV01_TOLERANCE = 1e-9;
    /// The same sum, of the same terms in another order.
    private static final double SAME_SUM = 1e-12;
    /// The option of `onTree`: a call at 100.
    private static final int CALL = 1;
    private static final Measure<?>[] BUMP_MEASURES = {Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY,
        Measures.EFFECTIVE_DV01, Measures.KEY_RATE_DV01, Measures.VEGA};

    // ----------------------------------------------------------------------------------------------------------------
    // Fixtures
    // ----------------------------------------------------------------------------------------------------------------

    private static LocalDate year(final int n) {
        return SETTLE.plusYears(n);
    }

    /// A bullet paying `coupon` a year on 100 for `years` years from settlement.
    private static CashflowSchedule bulletSchedule(final double coupon, final int years) {
        final FixedRate rate = new FixedRate(coupon, SIMPLE_ANNUAL);
        final List<Cashflow> cashflows = new ArrayList<>();
        for (int n = 1; n <= years; n++) {
            cashflows.add(new FixedCoupon(rate, year(n - 1), year(n)));
        }
        cashflows.add(new FullPrincipalPayment(year(years)));
        return CashflowSchedule.of(cashflows, 100.0);
    }

    private static CashflowInstrument instrument(final CashflowSchedule schedule,
            final List<EmbeddedOption> options) {
        return CashflowInstrument.builder(schedule, MARKET, ANNUAL, PriceConvention.DIRTY_PRICE).setOptions(options)
                .build();
    }

    /// Fabozzi's bond, with the options given.
    private static CashflowInstrument fabozzi(final List<EmbeddedOption> options) {
        return instrument(bulletSchedule(0.065, 4), options);
    }

    private static BermudanOptionStyle yearsOneToThree() {
        return new BermudanOptionStyle(List.of(year(1), year(2), year(3)), 0);
    }

    private static List<EmbeddedOption> callableAtPar() {
        return List.of(new EmbeddedFullCallOption(100.0, yearsOneToThree(), false));
    }

    private static List<EmbeddedOption> putableAtPar() {
        return List.of(new EmbeddedPutOption(100.0, yearsOneToThree(), false));
    }

    /// Fabozzi's zero curve, annual compounding on 30/360, so a payment at year n is n years out.
    private static ZeroRateCurve fabozziCurve() {
        final ZeroRateCurve.Builder builder = new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(ANNUAL);
        for (int n = 1; n <= ZEROS.length; n++) {
            builder.addPoint(n, ZEROS[n - 1]);
        }
        return builder.build();
    }

    /// A curve rising from 3% to 6% over 40 years, linear between its knots, on a basis.
    private static ZeroRateCurve risingCurve(final InterestRateBasis basis) {
        final ZeroRateCurve.Builder builder = new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(basis);
        for (final double years : new double[] {0.5, 1, 2, 5, 10, 20, 30, 40}) {
            builder.addPoint(years, 0.03 + 0.03 * years / 40.0);
        }
        return builder.build();
    }

    private static Scenario scenario(final ZeroRateCurve curve, final double volatility) {
        return Scenario.empty().overrideFactor(MARKET.getDiscountCurveSymbol(), curve)
                .overrideFactor(MARKET.getVolatilitySymbol(), new ConstantFactorPath<>(volatility));
    }

    private static OASQuote oasQuote(final double oas) {
        return new OASQuote(oas, MARKET.getDiscountCurveSymbol(), MARKET.getVolatilitySymbol(), SETTLE, SETTLE,
                MARKET);
    }

    private static PricingEngine engine(final Scenario scenario, final ValuationModel model) {
        return PricingEngine.of(PricingContext.builder(scenario).setModel(model)
                .setOptionConvention(OptionConventions.ALL_OPTIMAL).build());
    }

    private static Analysis analyze(final PricingEngine engine, final Priceable instrument, final Quote quote,
            final Measure<?>... measures) {
        return engine.analyze(instrument, quote, new LinkedHashSet<>(List.of(measures)));
    }

    private static MeasureResult.Failure<?> failure(final Analysis analysis, final Measure<?> measure) {
        return assertInstanceOf(MeasureResult.Failure.class, analysis.result(measure), measure.getName());
    }

    private static void assertRelative(final double expected, final double actual, final double tolerance,
            final String what) {
        assertEquals(expected, actual, tolerance * Math.abs(expected), what);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The test's own BDT tree (Fabozzi's four annual levels)
    // ----------------------------------------------------------------------------------------------------------------

    /// The rates of the four-level BDT tree calibrated to the zeros shifted by `shift`, at a volatility: level k's
    /// node j has the rate x_k·e^((k − 2j)σ), and x_k is found by bisection so that the level's state prices,
    /// discounted one year at 1/(1 + r), give the curve's discount factor to year k + 1.
    private static double[][] tree(final double shift, final double sigma) {
        final double[][] rates = new double[ZEROS.length][];
        double[] statePrices = {1.0};
        for (int k = 0; k < ZEROS.length; k++) {
            final double target = Math.pow(1.0 + ZEROS[k] + shift, -(k + 1));
            final double[] q = statePrices;
            final int level = k;
            double low = 0.0;
            double high = 1.0;
            for (int i = 0; i < 200; i++) {
                final double mid = 0.5 * (low + high);
                if (levelValue(q, level, mid, sigma) > target) {
                    low = mid;
                } else {
                    high = mid;
                }
            }
            final double x = 0.5 * (low + high);
            rates[k] = new double[k + 1];
            final double[] next = new double[k + 2];
            for (int j = 0; j <= k; j++) {
                rates[k][j] = x * Math.exp((k - 2 * j) * sigma);
                final double discounted = 0.5 * q[j] / (1.0 + rates[k][j]);
                next[j] += discounted;
                next[j + 1] += discounted;
            }
            statePrices = next;
        }
        return rates;
    }

    private static double levelValue(final double[] statePrices, final int k, final double x, final double sigma) {
        double sum = 0.0;
        for (int j = 0; j <= k; j++) {
            sum += statePrices[j] / (1.0 + x * Math.exp((k - 2 * j) * sigma));
        }
        return sum;
    }

    /// Fabozzi's bond on a tree at an OAS, by backward induction: at year 4 each node pays 106.5; a node's value is
    /// the mean of its children's values with their coupons, at 1/(1 + r + OAS); a call at 100 at years 1 to 3 caps
    /// the value after the coupon at 100, and a put at 100 floors it there.
    private static double onTree(final double[][] rates, final double oas, final int option) {
        double[] withCoupon = new double[ZEROS.length + 1];
        Arrays.fill(withCoupon, 106.5);
        double value = Double.NaN;
        for (int k = ZEROS.length - 1; k >= 0; k--) {
            final double[] next = new double[k + 1];
            for (int j = 0; j <= k; j++) {
                double v = 0.5 * (withCoupon[j] + withCoupon[j + 1]) / (1.0 + rates[k][j] + oas);
                if (k >= 1 && option > 0) {
                    v = Math.min(v, 100.0);
                } else if (k >= 1 && option < 0) {
                    v = Math.max(v, 100.0);
                }
                next[j] = v + 6.5;
                value = v;
            }
            withCoupon = next;
        }
        return value;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Effective duration, convexity and DV01 (R-19, R-20)
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("the test's unshifted tree gives F-007's hand value for Fabozzi's callable at 35bp")
    void handTree() {
        assertEquals(CALLABLE_AT_35, onTree(tree(0.0, SIGMA), OAS, CALL), HAND_TOLERANCE);
    }

    @Test
    @DisplayName("Fabozzi's callable: the effective duration, convexity and DV01 are the hand-built trees'")
    void fabozziEffective() {
        final Bumps bumps = Bumps.DEFAULT;
        final double delta = bumps.getParallelShift();
        final double v0 = onTree(tree(0.0, SIGMA), OAS, CALL);
        final double up = onTree(tree(delta, SIGMA), OAS, CALL);
        final double down = onTree(tree(-delta, SIGMA), OAS, CALL);
        final double duration = (down - up) / (2.0 * v0 * delta);
        final double convexity = (up + down - 2.0 * v0) / (v0 * delta * delta);
        final double dv01Shift = bumps.getDv01Shift();
        final double dv01 = (onTree(tree(-dv01Shift, SIGMA), OAS, CALL) - onTree(tree(dv01Shift, SIGMA), OAS, CALL))
                / 2.0;

        final Analysis analysis = analyze(engine(scenario(fabozziCurve(), SIGMA), LatticeModel.bdt()),
                fabozzi(callableAtPar()), oasQuote(OAS), Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY,
                Measures.EFFECTIVE_DV01, Measures.PRESENT_VALUE);
        assertEquals(v0, analysis.getDouble(Measures.PRESENT_VALUE), HAND_TOLERANCE);
        assertRelative(duration, analysis.getDouble(Measures.EFFECTIVE_DURATION), DURATION_TOLERANCE, "duration");
        assertEquals(convexity, analysis.getDouble(Measures.EFFECTIVE_CONVEXITY),
                Math.max(1e-6 * Math.abs(convexity), 1e-8), "convexity");
        assertRelative(dv01, analysis.getDouble(Measures.EFFECTIVE_DV01), DV01_TOLERANCE, "DV01");
    }

    @Test
    @DisplayName("the effective measures follow the context's bumps")
    void contextBumps() {
        final double delta = 0.001;
        final Bumps bumps = Bumps.builder().setParallelShift(delta).build();
        final double v0 = onTree(tree(0.0, SIGMA), OAS, CALL);
        final double duration = (onTree(tree(-delta, SIGMA), OAS, CALL) - onTree(tree(delta, SIGMA), OAS, CALL))
                / (2.0 * v0 * delta);
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario(fabozziCurve(), SIGMA))
                .setOptionConvention(OptionConventions.ALL_OPTIMAL).setBumps(bumps).build());
        assertRelative(duration, analyze(engine, fabozzi(callableAtPar()), oasQuote(OAS),
                Measures.EFFECTIVE_DURATION).getDouble(Measures.EFFECTIVE_DURATION), DURATION_TOLERANCE, "duration");
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Key-rate DV01s (R-21)
    // ----------------------------------------------------------------------------------------------------------------

    /// Ho's triangle of index i at a time, worked here: 1 at its tenor, linear to 0 at the adjacent ones, flat beyond
    /// the first and last.
    private static double triangle(final double[] tenors, final int i, final double t) {
        final int last = tenors.length - 1;
        if (t <= tenors[0]) {
            return i == 0 ? 1.0 : 0.0;
        }
        if (t >= tenors[last]) {
            return i == last ? 1.0 : 0.0;
        }
        for (int k = 0; k < last; k++) {
            if (t >= tenors[k] && t < tenors[k + 1]) {
                final double w = (t - tenors[k]) / (tenors[k + 1] - tenors[k]);
                return i == k ? 1.0 - w : (i == k + 1 ? w : 0.0);
            }
        }
        throw new IllegalStateException("unreachable");
    }

    /// The discount factor at a zero rate and a time, by the basis's formula: e^(−rt), or (1 + r)^(−t).
    private static double discount(final boolean continuous, final double rate, final double t) {
        return continuous ? Math.exp(-rate * t) : Math.pow(1.0 + rate, -t);
    }

    /// |g‴| at a rate (R-21): t³·e^(−rt) for continuous compounding, t(t + 1)(t + 2)·(1 + r)^(−(t + 3)) for
    /// annual.
    private static double thirdDerivative(final boolean continuous, final double rate, final double t) {
        return continuous ? t * t * t * Math.exp(-rate * t)
                : t * (t + 1.0) * (t + 2.0) * Math.pow(1.0 + rate, -(t + 3.0));
    }

    static Stream<Arguments> bullets() {
        return Stream.of(Arguments.of(10, true), Arguments.of(30, true), Arguments.of(10, false),
                Arguments.of(30, false));
    }

    @ParameterizedTest(name = "{0} years, continuous {1}")
    @MethodSource("bullets")
    @DisplayName("an option-free bullet: each key rate's DV01 is the test's, and they sum within R-21's bound")
    void bulletKeyRates(final int years, final boolean continuous) {
        final InterestRateBasis basis = continuous ? CONTINUOUS : ANNUAL;
        final ZeroRateCurve curve = risingCurve(basis);
        final CashflowSchedule schedule = bulletSchedule(0.05, years);
        final double spread = 0.002;
        final ZSpreadQuote quote = new ZSpreadQuote(spread, MARKET.getDiscountCurveSymbol(), SETTLE, SETTLE, MARKET);
        final Analysis analysis = analyze(engine(scenario(curve, SIGMA), DiscountingModel.INSTANCE),
                instrument(schedule, List.of()), quote, Measures.KEY_RATE_DV01, Measures.EFFECTIVE_DV01);
        final KeyRateDv01s keyRates = analysis.get(Measures.KEY_RATE_DV01);
        final double effective = analysis.getDouble(Measures.EFFECTIVE_DV01);

        final Bumps bumps = Bumps.DEFAULT;
        final double delta = bumps.getDv01Shift();
        final double[] tenors = bumps.getKeyTenors();
        final double[] dv01s = new double[tenors.length];
        double bound = 0.0;
        // The bond's payments: 5 a year on 100, and the 100 with the last coupon.
        for (int n = 1; n <= years; n++) {
            final double t = curve.getDayCount().yearFraction(SETTLE, year(n));
            final double amount = n == years ? 105.0 : 5.0;
            final double rate = curve.getAtYear(t) + spread;
            for (int i = 0; i < tenors.length; i++) {
                final double h = triangle(tenors, i, t) * delta;
                dv01s[i] += amount * (discount(continuous, rate - h, t) - discount(continuous, rate + h, t)) / 2.0;
            }
            // |g‴| is largest at the lowest rate of [−δ, δ] for both forms.
            bound += Math.abs(amount) * thirdDerivative(continuous, rate - delta, t);
        }
        bound = delta * delta * delta / 3.0 * bound + 1e-12;

        assertEquals(tenors.length, keyRates.size());
        for (int i = 0; i < tenors.length; i++) {
            assertEquals(tenors[i], keyRates.getTenors()[i]);
            // Absolute below 1: a key rate past the bond's maturity has a DV01 of 0.
            assertEquals(dv01s[i], keyRates.getDv01(i), SAME_SUM * Math.max(1.0, Math.abs(dv01s[i])),
                    "key rate " + tenors[i]);
        }
        assertEquals(effective, keyRates.sum(), bound, "the sum against EFFECTIVE_DV01");
    }

    @Test
    @DisplayName("Fabozzi's callable: the key-rate DV01s sum within 1% of the effective DV01")
    void fabozziKeyRates() {
        final Analysis analysis = analyze(engine(scenario(fabozziCurve(), SIGMA), LatticeModel.bdt()),
                fabozzi(callableAtPar()), oasQuote(OAS), Measures.KEY_RATE_DV01, Measures.EFFECTIVE_DV01);
        final double effective = analysis.getDouble(Measures.EFFECTIVE_DV01);
        final KeyRateDv01s keyRates = analysis.get(Measures.KEY_RATE_DV01);
        // Measured: EFFECTIVE_DV01 0.0237486 per 100, the sum 0.0236375, 0.468% below it, through the call's
        // exercise kinks and the cross terms that a callable's value is not linear in (R-21).
        assertEquals(effective, keyRates.sum(), 0.01 * Math.abs(effective));
        assertTrue(effective > 0.0, "a long bond loses value as rates rise");
    }

    @Test
    @DisplayName("with one key tenor, its DV01 is the effective DV01, bit for bit")
    void oneKeyTenor() {
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario(risingCurve(ANNUAL), SIGMA))
                .setModel(DiscountingModel.INSTANCE).setBumps(Bumps.builder().setKeyTenors(5.0).build()).build());
        final Analysis analysis = analyze(engine, instrument(bulletSchedule(0.05, 10), List.of()),
                new PriceQuote(100.0, SETTLE, SETTLE, MARKET), Measures.KEY_RATE_DV01, Measures.EFFECTIVE_DV01);
        final KeyRateDv01s keyRates = analysis.get(Measures.KEY_RATE_DV01);
        assertEquals(1, keyRates.size());
        assertEquals(0, Double.compare(analysis.getDouble(Measures.EFFECTIVE_DV01), keyRates.getDv01(0)));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Vega (R-23)
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("vega is 0 exactly for an option-free bond under bdt(), with no volatility in the scenario")
    void vegaOptionFree() {
        final Scenario scenario = Scenario.empty().overrideFactor(MARKET.getDiscountCurveSymbol(), fabozziCurve());
        final Analysis analysis = analyze(engine(scenario, LatticeModel.bdt()), fabozzi(List.of()),
                new PriceQuote(104.0, SETTLE, SETTLE, MARKET), Measures.VEGA);
        assertEquals(0, Double.compare(0.0, analysis.getDouble(Measures.VEGA)));
        assertTrue(analysis.getNotes(Measures.VEGA).isEmpty());
    }

    @Test
    @DisplayName("vega is negative for a callable and positive for a putable, a central difference with no note")
    void vegaSigns() {
        final PricingEngine engine = engine(scenario(fabozziCurve(), SIGMA), LatticeModel.bdt());
        final Analysis callable = analyze(engine, fabozzi(callableAtPar()), oasQuote(OAS), Measures.VEGA);
        final Analysis putable = analyze(engine, fabozzi(putableAtPar()), oasQuote(OAS), Measures.VEGA);
        assertTrue(callable.getDouble(Measures.VEGA) < 0.0, "the issuer's call gains value with volatility");
        assertTrue(putable.getDouble(Measures.VEGA) > 0.0, "the holder's put gains value with volatility");
        assertTrue(callable.getNotes(Measures.VEGA).isEmpty());
        // The central difference, from the test's own trees.
        final double central = (onTree(tree(0.0, SIGMA + 0.01), OAS, CALL)
                - onTree(tree(0.0, SIGMA - 0.01), OAS, CALL)) / 2.0;
        assertEquals(central, callable.getDouble(Measures.VEGA), HAND_TOLERANCE);
    }

    @Test
    @DisplayName("below the volatility shift, vega is the forward difference, with its note")
    void vegaForwardDifference() {
        final double sigma = 0.005;
        final CashflowInstrument bond = fabozzi(callableAtPar());
        final Analysis analysis = analyze(engine(scenario(fabozziCurve(), sigma), LatticeModel.bdt()), bond,
                oasQuote(OAS), Measures.VEGA);
        final double atSigma = analyze(engine(scenario(fabozziCurve(), sigma), LatticeModel.bdt()), bond,
                oasQuote(OAS), Measures.PRESENT_VALUE).getDouble(Measures.PRESENT_VALUE);
        final double up = analyze(engine(scenario(fabozziCurve(), sigma + 0.01), LatticeModel.bdt()), bond,
                oasQuote(OAS), Measures.PRESENT_VALUE).getDouble(Measures.PRESENT_VALUE);
        assertEquals(up - atSigma, analysis.getDouble(Measures.VEGA), 1e-10);
        assertEquals(Set.of(MeasureNote.FORWARD_DIFFERENCE), analysis.getNotes(Measures.VEGA));
        assertEquals(onTree(tree(0.0, sigma + 0.01), OAS, CALL) - onTree(tree(0.0, sigma), OAS, CALL),
                analysis.getDouble(Measures.VEGA), 1e-10);
    }

    @Test
    @DisplayName("at a volatility equal to the shift, σ − Δσ is 0, allowed: the central difference, with no note")
    void vegaAtTheShift() {
        final Analysis analysis = analyze(engine(scenario(fabozziCurve(), 0.01), LatticeModel.bdt()),
                fabozzi(callableAtPar()), oasQuote(OAS), Measures.VEGA);
        assertTrue(analysis.getNotes(Measures.VEGA).isEmpty());
        assertEquals((onTree(tree(0.0, 0.02), OAS, CALL) - onTree(tree(0.0, 0.0), OAS, CALL)) / 2.0,
                analysis.getDouble(Measures.VEGA), HAND_TOLERANCE);
    }

    /// A volatility of 0.02 at Fabozzi's level dates and 0.005 between them, where the lattice never reads it.
    private record BetweenLevels() implements FactorPath<Double> {

        @Override
        public Double getAtDate(final LocalDate date) {
            return date.getDayOfMonth() == SETTLE.getDayOfMonth() && date.getMonth() == SETTLE.getMonth() ? 0.02
                    : 0.005;
        }

        @Override
        public boolean isConstant() {
            return false;
        }
    }

    @Test
    @DisplayName("vega reads the volatility at the lattice's dates only: low values between them leave it central")
    void vegaDates() {
        final Scenario scenario = Scenario.empty().overrideFactor(MARKET.getDiscountCurveSymbol(), fabozziCurve())
                .overrideFactor(MARKET.getVolatilitySymbol(), new BetweenLevels());
        final Analysis analysis = analyze(engine(scenario, LatticeModel.bdt()), fabozzi(callableAtPar()),
                oasQuote(OAS), Measures.VEGA);
        assertTrue(analysis.getNotes(Measures.VEGA).isEmpty());
        assertEquals((onTree(tree(0.0, 0.03), OAS, CALL) - onTree(tree(0.0, 0.01), OAS, CALL)) / 2.0,
                analysis.getDouble(Measures.VEGA), HAND_TOLERANCE);
    }

    @Test
    @DisplayName("a parallel shift too small to resolve gives an effective convexity of INVALID_INPUT, not a NaN")
    void unresolvableShift() {
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario(fabozziCurve(), SIGMA))
                .setModel(DiscountingModel.INSTANCE).setBumps(Bumps.builder().setParallelShift(1e-200).build())
                .build());
        final Analysis analysis = analyze(engine, fabozzi(List.of()), new PriceQuote(104.0, SETTLE, SETTLE, MARKET),
                Measures.EFFECTIVE_CONVEXITY, Measures.EFFECTIVE_DV01);
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure(analysis, Measures.EFFECTIVE_CONVEXITY).kind());
        assertInstanceOf(MeasureResult.Value.class, analysis.result(Measures.EFFECTIVE_DV01));
    }

    @Test
    @DisplayName("a shift whose second difference is lost to rounding gives INVALID_INPUT, not a convexity of 0")
    void unresolvedConvexity() {
        // At 1e-9, the bullet's convexity of about 15.9 changes V+ + V- - 2·V0 by about 1.7e-15, below the bound of
        // 64 ulps of 104, about 9e-13.
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario(fabozziCurve(), SIGMA))
                .setModel(DiscountingModel.INSTANCE).setBumps(Bumps.builder().setParallelShift(1e-9).build())
                .build());
        final Analysis analysis = analyze(engine, fabozzi(List.of()), new PriceQuote(104.0, SETTLE, SETTLE, MARKET),
                Measures.EFFECTIVE_CONVEXITY, Measures.EFFECTIVE_DURATION);
        final MeasureResult.Failure<?> failure = failure(analysis, Measures.EFFECTIVE_CONVEXITY);
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure.kind());
        assertTrue(failure.message().contains("too small"), failure.message());
        assertInstanceOf(MeasureResult.Value.class, analysis.result(Measures.EFFECTIVE_DURATION));
        // At the default shift the convexity has its value.
        assertInstanceOf(MeasureResult.Value.class, analyze(engine(scenario(fabozziCurve(), SIGMA),
                DiscountingModel.INSTANCE), fabozzi(List.of()), new PriceQuote(104.0, SETTLE, SETTLE, MARKET),
                Measures.EFFECTIVE_CONVEXITY).result(Measures.EFFECTIVE_CONVEXITY));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Section 9's table, floating cash flows, held lattices and a caller's model
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("section 9: under DiscountingModel a bullet's curve bumps have values and its vega does not apply")
    void discountingBullet() {
        final Analysis analysis = analyze(engine(scenario(fabozziCurve(), SIGMA), DiscountingModel.INSTANCE),
                fabozzi(List.of()), new PriceQuote(104.0, SETTLE, SETTLE, MARKET), BUMP_MEASURES);
        for (final Measure<?> measure : BUMP_MEASURES) {
            if (measure.equals(Measures.VEGA)) {
                assertEquals(MeasureErrorKind.NOT_APPLICABLE, failure(analysis, measure).kind());
            } else {
                assertInstanceOf(MeasureResult.Value.class, analysis.result(measure), measure.getName());
            }
        }
    }

    @Test
    @DisplayName("section 9: under DiscountingModel every bump measure of a callable is NOT_APPLICABLE")
    void discountingCallable() {
        final Analysis analysis = analyze(engine(scenario(fabozziCurve(), SIGMA), DiscountingModel.INSTANCE),
                fabozzi(callableAtPar()), new PriceQuote(102.0, SETTLE, SETTLE, MARKET), BUMP_MEASURES);
        for (final Measure<?> measure : BUMP_MEASURES) {
            assertEquals(MeasureErrorKind.NOT_APPLICABLE, failure(analysis, measure).kind(), measure.getName());
        }
    }

    @Test
    @DisplayName("section 9: under bdt() and bdt(Scope.ALL) every bump measure has a value, bullet and callable")
    void latticeColumn() {
        for (final ValuationModel model : List.of(LatticeModel.bdt(), LatticeModel.bdt(LatticeModel.Scope.ALL))) {
            for (final List<EmbeddedOption> options : List.of(List.<EmbeddedOption>of(), callableAtPar())) {
                final Analysis analysis = analyze(engine(scenario(fabozziCurve(), SIGMA), model), fabozzi(options),
                        new PriceQuote(102.0, SETTLE, SETTLE, MARKET), BUMP_MEASURES);
                for (final Measure<?> measure : BUMP_MEASURES) {
                    assertInstanceOf(MeasureResult.Value.class, analysis.result(measure),
                            model.getName() + " " + measure.getName());
                }
            }
        }
    }

    @Test
    @DisplayName("on the curve, the bumps equal DiscountingModel's, bit for bit")
    void onTheCurve() {
        final Quote quote = new PriceQuote(104.0, SETTLE, SETTLE, MARKET);
        final Analysis lattice = analyze(engine(scenario(fabozziCurve(), SIGMA), LatticeModel.bdt()),
                fabozzi(List.of()), quote, BUMP_MEASURES);
        final Analysis discounting = analyze(engine(scenario(fabozziCurve(), SIGMA), DiscountingModel.INSTANCE),
                fabozzi(List.of()), quote, BUMP_MEASURES);
        for (final Measure<?> measure : List.of(Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY,
                Measures.EFFECTIVE_DV01, Measures.KEY_RATE_DV01)) {
            assertEquals(discounting.get(measure), lattice.get(measure), measure.getName());
        }
    }

    @Test
    @DisplayName("a floating-rate bond's curve bumps are NOT_APPLICABLE, and its other measures have values (R-24a)")
    void floating() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.floating();
        final Scenario scenario = AnalyzeAgainstBondTest.withIndex(AnalyzeAgainstBondTest.scenario(bond.getMarket(),
                0.04), 0.04).overrideFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(SIGMA));
        final Analysis analysis = analyze(engine(scenario, LatticeModel.bdt()), bond,
                Quote.ofPrice(100.0, LocalDate.of(2026, 1, 15), bond.getMarket()), Measures.EFFECTIVE_DURATION,
                Measures.EFFECTIVE_CONVEXITY, Measures.EFFECTIVE_DV01, Measures.KEY_RATE_DV01, Measures.VEGA,
                Measures.PRICE, Measures.Z_SPREAD, Measures.OAS);
        for (final Measure<?> measure : List.of(Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY,
                Measures.EFFECTIVE_DV01, Measures.KEY_RATE_DV01)) {
            assertEquals(MeasureErrorKind.NOT_APPLICABLE, failure(analysis, measure).kind(), measure.getName());
        }
        for (final Measure<?> measure : List.of(Measures.VEGA, Measures.PRICE, Measures.Z_SPREAD, Measures.OAS)) {
            assertInstanceOf(MeasureResult.Value.class, analysis.result(measure), measure.getName());
        }
    }

    private static List<LocalDate> fabozziLatticeDates(final CashflowInstrument bond) {
        return CashflowOASCalculations.latticeDates(bond.getPricingTerms().getCashflows(), SETTLE, SETTLE,
                bond.getPricingTerms().getOptions(), OptionConventions.ALL_OPTIMAL, Scenario.empty());
    }

    @Test
    @DisplayName("a held lattice is recalibrated on its own curve: the bumps equal a built lattice's, bit for bit")
    void heldLattice() {
        final CashflowInstrument bond = fabozzi(callableAtPar());
        final ZeroRateCurve curve = fabozziCurve();
        final FactorPath<Double> volatility = new ConstantFactorPath<>(SIGMA);
        final RateLattice lattice = new RateLattice(fabozziLatticeDates(bond), curve, volatility);
        final Scenario held = Scenario.empty().overrideFactor(MARKET.getDiscountLatticeSymbol(), lattice);
        final Scenario built = Scenario.empty().overrideFactor(MARKET.getDiscountCurveSymbol(), curve)
                .overrideFactor(MARKET.getVolatilitySymbol(), volatility);
        final Analysis fromHeld = analyze(engine(held, LatticeModel.bdt()), bond, oasQuote(OAS), BUMP_MEASURES);
        final Analysis fromBuilt = analyze(engine(built, LatticeModel.bdt()), bond, oasQuote(OAS), BUMP_MEASURES);
        for (final Measure<?> measure : BUMP_MEASURES) {
            assertEquals(fromBuilt.get(measure), fromHeld.get(measure), measure.getName());
        }
    }

    /// A rate lattice of a subclass: the same branches, but not the class the valuation can rebuild.
    private static final class OtherLattice extends RateLattice {

        OtherLattice(final List<LocalDate> dates, final ZeroRateCurve curve, final FactorPath<Double> volatility) {
            super(dates, curve, volatility, (level, position) -> 0.5);
        }
    }

    @Test
    @DisplayName("a held lattice of a subclass is not rebuilt as BDT's: its bumps are NOT_APPLICABLE")
    void heldSubclass() {
        final CashflowInstrument bond = fabozzi(callableAtPar());
        final RateLattice lattice = new OtherLattice(fabozziLatticeDates(bond), fabozziCurve(),
                new ConstantFactorPath<>(SIGMA));
        final Scenario held = Scenario.empty().overrideFactor(MARKET.getDiscountLatticeSymbol(), lattice);
        final Analysis analysis = analyze(engine(held, LatticeModel.bdt()), bond, oasQuote(OAS),
                Measures.EFFECTIVE_DV01, Measures.VEGA, Measures.PRICE);
        assertEquals(MeasureErrorKind.NOT_APPLICABLE, failure(analysis, Measures.EFFECTIVE_DV01).kind());
        assertEquals(MeasureErrorKind.NOT_APPLICABLE, failure(analysis, Measures.VEGA).kind());
        assertInstanceOf(MeasureResult.Value.class, analysis.result(Measures.PRICE));
    }

    /// How the caller's model recalibrates: not at all, failing, or to a valuation that refuses the spread.
    private enum Recalibration { NONE, FAILING, REFUSING, NOT_FINITE }

    /// A caller's model on the curve, with one of those recalibrations.
    private record CallerModel(Recalibration recalibration) implements ValuationModel {

        @Override
        public String getName() {
            return "caller";
        }

        @Override
        public SpreadKind getSpreadKind() {
            return SpreadKind.Z_SPREAD;
        }

        @Override
        public boolean valuesRateDependentOptions() {
            return false;
        }

        @Override
        public boolean hasVolatility() {
            return false;
        }

        @Override
        public ModelValuation prepare(final ValuationRequest request) {
            final ModelValuation discounting = DiscountingModel.INSTANCE.prepare(request);
            return new ModelValuation() {
                @Override
                public double presentValue(final double spread) {
                    return discounting.presentValue(spread);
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
                    return switch (recalibration) {
                        case NONE -> ModelValuation.super.withCurveShift(shift);
                        case FAILING -> throw new LatticeCalibrationException(0, SETTLE, year(1), 0.97,
                                "the test's failure", null);
                        case REFUSING, NOT_FINITE -> new ModelValuation() {
                            @Override
                            public double presentValue(final double spread) {
                                if (recalibration == Recalibration.NOT_FINITE) {
                                    return Double.NaN;
                                }
                                throw new IllegalArgumentException("spread: outside the shifted domain");
                            }

                            @Override
                            public ModelSensitivity sensitivity(final double spread) {
                                throw new UnsupportedOperationException("not used");
                            }

                            @Override
                            public ModelLives lives(final double spread) {
                                throw new UnsupportedOperationException("not used");
                            }
                        };
                    };
                }
            };
        }
    }

    @Test
    @DisplayName("a caller's model with no recalibration has no bumps; one that fails it, CALIBRATION_FAILED")
    void callerModel() {
        final Quote quote = new PriceQuote(104.0, SETTLE, SETTLE, MARKET);
        final Analysis without = analyze(engine(scenario(fabozziCurve(), SIGMA), new CallerModel(Recalibration.NONE)),
                fabozzi(List.of()), quote, Measures.EFFECTIVE_DV01, Measures.KEY_RATE_DV01, Measures.OAS);
        assertEquals(MeasureErrorKind.NOT_APPLICABLE, failure(without, Measures.EFFECTIVE_DV01).kind());
        assertEquals(MeasureErrorKind.NOT_APPLICABLE, failure(without, Measures.KEY_RATE_DV01).kind());
        assertInstanceOf(MeasureResult.Value.class, without.result(Measures.OAS));

        final Analysis failing = analyze(engine(scenario(fabozziCurve(), SIGMA),
                new CallerModel(Recalibration.FAILING)),
                fabozzi(List.of()), quote, Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_DV01, Measures.OAS);
        assertEquals(MeasureErrorKind.CALIBRATION_FAILED, failure(failing, Measures.EFFECTIVE_DURATION).kind());
        assertEquals(MeasureErrorKind.CALIBRATION_FAILED, failure(failing, Measures.EFFECTIVE_DV01).kind());
        assertInstanceOf(MeasureResult.Value.class, failing.result(Measures.OAS));

        final Analysis refusing = analyze(engine(scenario(fabozziCurve(), SIGMA),
                new CallerModel(Recalibration.REFUSING)), fabozzi(List.of()), quote, Measures.EFFECTIVE_DURATION,
                Measures.KEY_RATE_DV01, Measures.OAS, Measures.PRICE, Measures.AVERAGE_LIFE);
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure(refusing, Measures.EFFECTIVE_DURATION).kind());
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure(refusing, Measures.KEY_RATE_DV01).kind());
        for (final Measure<?> measure : List.of(Measures.OAS, Measures.PRICE, Measures.AVERAGE_LIFE)) {
            assertInstanceOf(MeasureResult.Value.class, refusing.result(measure), measure.getName());
        }

        // A key rate's value that is not finite is refused, not returned inside the DV01s.
        final Analysis notFinite = analyze(engine(scenario(fabozziCurve(), SIGMA),
                new CallerModel(Recalibration.NOT_FINITE)), fabozzi(List.of()), quote, Measures.KEY_RATE_DV01);
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure(notFinite, Measures.KEY_RATE_DV01).kind());
    }
}
