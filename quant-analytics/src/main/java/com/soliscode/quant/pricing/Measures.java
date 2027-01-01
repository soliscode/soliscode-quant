/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.pricing.Measure.DateMeasure;
import com.soliscode.quant.pricing.Measure.KeyRateMeasure;
import com.soliscode.quant.pricing.Measure.RedemptionDateMeasure;
import com.soliscode.quant.pricing.Measure.RedemptionPriceMeasure;
import com.soliscode.quant.pricing.Measure.ValueMeasure;
import com.soliscode.quant.pricing.Measure.YieldMeasure;
import com.soliscode.quant.pricing.Measure.YieldRiskMeasure;
import com.soliscode.quant.rate.InterestRateBasis;

/// The measures [PricingEngine#analyze] computes (F-001 requirements R-10 to R-18 and R-24, design sections 7 and
/// 19.8), each with one meaning. Below, PV is the present value at settlement from the quote's price, accrued
/// interest included, and a derivative is taken at the solved value of its variable, by automatic differentiation.
///
/// The measures that bump the curve or the volatility (R-19 to R-23) hold the model's spread at [#OAS] and revalue
/// the instrument with the model recalibrated to each shifted curve or volatility, by the context's [Bumps]. V₀ is
/// the model's value at that spread on the curve unshifted, and V₊ and V₋ its values with the shift added and taken
/// away. The differences are not scaled by the shift: a DV01 is per δ as set, 1bp by default, and vega per Δσ as
/// set, a point of volatility by default.
///
/// Where the instrument's terms have a [YieldView] (F-002 design section 5), [#PRICE], [#PRICE_TO_WORST],
/// [#REDEMPTION_PRICE] and [#WORST_PRICE] are in the quote's unit, and the yields are of the view's cash flows, on the
/// view's yield basis if it has one. Every other amount is in money: with u the money one unit of the quote is worth,
/// [#PRESENT_VALUE] is u times a clean [#PRICE] plus [#ACCRUED]. Below, "the yield basis" is then the view's, else the
/// terms', and "the price with the accrued interest" is the price in money.
///
/// A measure on a basis of its own is equal to another of the same kind on a basis equal by `equals`, so an analysis
/// holds the two as one measure. A caller's `InterestRateBasis` subclass that overrides an accessor (`getDayCount()`,
/// say) so that it measures times differently must override `equals` too, or it is one measure with the basis it
/// equals; the engine compiles and caches each basis with its class (design section 19.7).
public final class Measures {

    /// The price that the instrument's price convention quotes (clean for the US markets), from the quote (R-11).
    public static final Measure<Double> PRICE = new ValueMeasure(ValueMeasure.ValueKind.PRICE);

    /// The value at settlement: the price with the accrued interest the price convention adds (R-12).
    public static final Measure<Double> PRESENT_VALUE = new ValueMeasure(ValueMeasure.ValueKind.PRESENT_VALUE);

    /// The accrued interest at settlement, by the market convention (R-13; F-006). From a coupon's ex-coupon date it is
    /// the interest accrued less the coupon, a negative amount that the seller pays the buyer.
    public static final Measure<Double> ACCRUED = new ValueMeasure(ValueMeasure.ValueKind.ACCRUED);

    /// The yield on the instrument's yield basis that gives the price by F-006's calculation, with the options
    /// exercised by the context's option convention: a yield to maturity, to call or to put as it says (R-14).
    public static final Measure<Double> YIELD = new YieldMeasure(YieldKind.CONVENTION, null);

    /// The date [#YIELD] prices to (R-14).
    public static final Measure<LocalDate> REDEMPTION_DATE = new RedemptionDateMeasure(YieldKind.CONVENTION, null);

    /// What is paid at [#REDEMPTION_DATE], for the original notional (R-14): with a [YieldView] what its cash flows
    /// pay, an exercise's price times the view's scale.
    public static final Measure<Double> REDEMPTION_PRICE = new RedemptionPriceMeasure(YieldKind.CONVENTION, null);

    /// The lowest yield over the redemptions the instrument's options allow, whatever the context's convention, on
    /// the yield basis (R-15: SSCM, and MSRB Rule G-15(a) for municipals).
    public static final Measure<Double> YIELD_TO_WORST = new YieldMeasure(YieldKind.TO_WORST, null);

    /// The price of the quote taken as a yield to worst, the inverse of [#YIELD_TO_WORST] (F-001 design section
    /// 22.11): from a yield or benchmark spread quote, the lowest price at the quoted yield, on the quote's basis
    /// (its own, else the instrument's), over the redemptions [#YIELD_TO_WORST] takes, each call forced on its date
    /// (MSRB Rule G-15(a)(i)(A)(5)); from any other quote, its price ([#PRICE]), which the yield to worst it implies
    /// prices back to, so nothing is solved, even where [#YIELD_TO_WORST] itself has no value. The lowest price of a
    /// negative notional is the lowest in size.
    public static final Measure<Double> PRICE_TO_WORST = new ValueMeasure(ValueMeasure.ValueKind.PRICE_TO_WORST);

    /// The date [#YIELD_TO_WORST] prices to; on a tie, the later (R-15; F-006 D-5).
    public static final Measure<LocalDate> WORST_DATE = new RedemptionDateMeasure(YieldKind.TO_WORST, null);

    /// What the redemption of [#WORST_DATE] pays, for the original notional, as [#REDEMPTION_PRICE] is (R-15).
    public static final Measure<Double> WORST_PRICE = new RedemptionPriceMeasure(YieldKind.TO_WORST, null);

    /// The discount margin of a floating-rate note: [#YIELD], which is then the index plus the margin, less the index
    /// that the note's [YieldView] holds (`YieldFlows.referenceRate`). Not applicable where the view has no such rate,
    /// or the terms have no view (F-002 requirements R-33).
    public static final Measure<Double> DISCOUNT_MARGIN = new ValueMeasure(ValueMeasure.ValueKind.DISCOUNT_MARGIN);

    /// The rate at which a swap is worth nothing: the fixed rate of its fixed leg, or for a swap of two floating legs
    /// the spread of one (F-002 requirements R-39). It is found on the discount curve with no spread, whatever the
    /// quote and the model: from a formula where the value is linear in the rate, and otherwise solved for
    /// ([PricingContext#getParRateSolverConfig()]). A value with no change of sign between the solver's bounds is not
    /// converged, and one that is 0 whatever the rate, as after the last payment, is an invalid input. Where there are
    /// several such rates it is one of them. Not applicable to terms with no such rate
    /// ([PricingTerms#getParRateCashflows()]).
    public static final Measure<Double> PAR_RATE = new ValueMeasure(ValueMeasure.ValueKind.PAR_RATE);

    /// The spread over the discount curve's zero rates that gives the present value, with the options applied by
    /// the convention, whatever the model (R-16).
    public static final Measure<Double> Z_SPREAD = new ValueMeasure(ValueMeasure.ValueKind.Z_SPREAD);

    /// The date the curve's walk redeems to at [#Z_SPREAD], which can differ from [#REDEMPTION_DATE] under an
    /// optimal-exercise convention (R-16).
    public static final Measure<LocalDate> Z_SPREAD_REDEMPTION_DATE =
            new DateMeasure(DateMeasure.DateKind.Z_SPREAD_REDEMPTION_DATE);

    /// The spread of the context's model that gives the present value (R-16). Under `DiscountingModel` it is the
    /// z-spread, and not applicable to an instrument with an option whose exercise depends on rates.
    public static final Measure<Double> OAS = new ValueMeasure(ValueMeasure.ValueKind.OAS);

    /// −(1/PV)·dPV/dy at [#YIELD] (R-17; Tuckman and Serrat, chapter 4).
    public static final Measure<Double> MODIFIED_DURATION = modifiedDuration(YieldKind.CONVENTION, null);

    /// (1/PV)·d²PV/dy² at [#YIELD] (R-17; Tuckman and Serrat, chapter 4).
    public static final Measure<Double> MODIFIED_CONVEXITY = modifiedConvexity(YieldKind.CONVENTION, null);

    /// −dPV/dy × 0.0001 at [#YIELD]: the yield-based DV01 (R-17, D-2; Tuckman and Serrat, chapter 4).
    public static final Measure<Double> DV01 = dv01(YieldKind.CONVENTION, null);

    /// −(1/PV)·dPV/ds at [#Z_SPREAD] (R-18).
    public static final Measure<Double> Z_SPREAD_DURATION = new ValueMeasure(ValueMeasure.ValueKind.Z_SPREAD_DURATION);

    /// (1/PV)·d²PV/ds² at [#Z_SPREAD] (R-18).
    public static final Measure<Double> Z_SPREAD_CONVEXITY =
            new ValueMeasure(ValueMeasure.ValueKind.Z_SPREAD_CONVEXITY);

    /// −(1/PV)·dPV/ds at [#OAS], on the model (R-18).
    public static final Measure<Double> OAS_DURATION = new ValueMeasure(ValueMeasure.ValueKind.OAS_DURATION);

    /// (1/PV)·d²PV/ds² at [#OAS], on the model (R-18).
    public static final Measure<Double> OAS_CONVEXITY = new ValueMeasure(ValueMeasure.ValueKind.OAS_CONVEXITY);

    /// (V₋ − V₊)/(2·V₀·Δ), for a parallel shift of ±Δ to every zero rate of the curve, [Bumps#getParallelShift()]
    /// (R-19; F. J. Fabozzi, *Bond Markets, Analysis, and Strategies*, 9th ed., Pearson, 2016, chapter 4, "The
    /// Measurement of Interest-Rate Risk", and the CFA Institute curriculum reading "Valuation and Analysis of Bonds
    /// with Embedded Options"; page not cited).
    ///
    /// It is relative to the value, so it is not applicable at a value of 0, and is large and says little for a swap
    /// worth almost nothing, as one just struck at its par rate is: use [#EFFECTIVE_DV01].
    public static final Measure<Double> EFFECTIVE_DURATION =
            new ValueMeasure(ValueMeasure.ValueKind.EFFECTIVE_DURATION);

    /// (V₊ + V₋ − 2·V₀)/(V₀·Δ²), for the parallel shift of [#EFFECTIVE_DURATION] (R-19): the CFA Institute
    /// curriculum reading's effective convexity ("Valuation and Analysis of Bonds with Embedded Options"), the central
    /// estimate of (1/V)·d²V/dy², as [#MODIFIED_CONVEXITY] is. It is twice Fabozzi's "convexity measure" (chapter 4),
    /// whose denominator is 2·V₀·Δ².
    public static final Measure<Double> EFFECTIVE_CONVEXITY =
            new ValueMeasure(ValueMeasure.ValueKind.EFFECTIVE_CONVEXITY);

    /// (V₋ − V₊)/2, for a parallel shift of ±δ, [Bumps#getDv01Shift()]: the change for a shift of the curve, where
    /// [#DV01] is the change for one of the yield (R-20, R-22, D-2).
    public static final Measure<Double> EFFECTIVE_DV01 = new ValueMeasure(ValueMeasure.ValueKind.EFFECTIVE_DV01);

    /// For each key tenor of [Bumps#getKeyTenors()], (V₋ − V₊)/2 for Ho's triangular shift of ±δ at it (R-21; Ho,
    /// "Key Rate Durations: Measures of Interest Rate Risks", *Journal of Fixed Income* 2(2), 1992).
    public static final Measure<KeyRateDv01s> KEY_RATE_DV01 =
            new KeyRateMeasure(KeyRateMeasure.KeyRateKind.KEY_RATE_DV01);

    /// (V(σ + Δσ) − V(σ − Δσ))/2, for a shift of ±Δσ, [Bumps#getVolatilityShift()], to every volatility of the
    /// model's path; where σ − Δσ would be negative at a date the model reads, the forward difference
    /// V(σ + Δσ) − V(σ), noted [MeasureNote#FORWARD_DIFFERENCE] (R-23, D-9). Not applicable under a model with no
    /// volatility.
    public static final Measure<Double> VEGA = new ValueMeasure(ValueMeasure.ValueKind.VEGA);

    /// The model's average life at [#OAS], in years (R-24).
    public static final Measure<Double> AVERAGE_LIFE = new ValueMeasure(ValueMeasure.ValueKind.AVERAGE_LIFE);

    /// The model's maximum life at [#OAS], in years: under `DiscountingModel`, the years on the curve's day count to
    /// the date its walk redeems to (R-24; F-007 R-23).
    public static final Measure<Double> MAXIMUM_LIFE = new ValueMeasure(ValueMeasure.ValueKind.MAXIMUM_LIFE);

    private Measures() {
    }

    /// Returns the price of a kind of yield: [#PRICE] for [YieldKind#CONVENTION], [#PRICE_TO_WORST] for
    /// [YieldKind#TO_WORST].
    ///
    /// @param kind the kind of yield.
    /// @return the measure.
    /// @throws NullPointerException if `kind` is `null`.
    public static Measure<Double> price(final YieldKind kind) {
        return switch (Objects.requireNonNull(kind, "kind")) {
            case CONVENTION -> PRICE;
            case TO_WORST -> PRICE_TO_WORST;
        };
    }

    /// Returns [#YIELD] on a basis of the caller's choosing.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    @SuppressWarnings("NamedLikeContextualKeyword") // R-10 names it; callers write it qualified, Measures.yield(b)
    public static Measure<Double> yield(final InterestRateBasis basis) {
        return new YieldMeasure(YieldKind.CONVENTION, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns [#YIELD_TO_WORST] on a basis of the caller's choosing.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    public static Measure<Double> yieldToWorst(final InterestRateBasis basis) {
        return new YieldMeasure(YieldKind.TO_WORST, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns [#REDEMPTION_DATE] of the yield on a basis.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    public static Measure<LocalDate> redemptionDate(final InterestRateBasis basis) {
        return new RedemptionDateMeasure(YieldKind.CONVENTION, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns [#REDEMPTION_PRICE] of the yield on a basis.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    public static Measure<Double> redemptionPrice(final InterestRateBasis basis) {
        return new RedemptionPriceMeasure(YieldKind.CONVENTION, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns [#WORST_DATE] of the yield to worst on a basis.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    public static Measure<LocalDate> worstDate(final InterestRateBasis basis) {
        return new RedemptionDateMeasure(YieldKind.TO_WORST, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns [#WORST_PRICE] of the yield to worst on a basis.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    public static Measure<Double> worstPrice(final InterestRateBasis basis) {
        return new RedemptionPriceMeasure(YieldKind.TO_WORST, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns [#MODIFIED_DURATION] at the yield on a basis.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    public static Measure<Double> modifiedDuration(final InterestRateBasis basis) {
        return modifiedDuration(YieldKind.CONVENTION, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns the modified duration at the yield of a kind, on a basis: with [YieldKind#TO_WORST], at the yield to
    /// worst, on the walk of the redemption it selects (R-17).
    ///
    /// @param kind  the yield's kind.
    /// @param basis the basis, or `null` for the instrument's.
    /// @return the measure.
    /// @throws NullPointerException if `kind` is `null`.
    public static Measure<Double> modifiedDuration(final YieldKind kind,
            final @Nullable InterestRateBasis basis) {
        return new YieldRiskMeasure(YieldRiskMeasure.Risk.MODIFIED_DURATION, kind, basis);
    }

    /// Returns [#MODIFIED_CONVEXITY] at the yield on a basis.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    public static Measure<Double> modifiedConvexity(final InterestRateBasis basis) {
        return modifiedConvexity(YieldKind.CONVENTION, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns the modified convexity at the yield of a kind, on a basis (R-17).
    ///
    /// @param kind  the yield's kind.
    /// @param basis the basis, or `null` for the instrument's.
    /// @return the measure.
    /// @throws NullPointerException if `kind` is `null`.
    public static Measure<Double> modifiedConvexity(final YieldKind kind,
            final @Nullable InterestRateBasis basis) {
        return new YieldRiskMeasure(YieldRiskMeasure.Risk.MODIFIED_CONVEXITY, kind, basis);
    }

    /// Returns [#DV01] at the yield on a basis.
    ///
    /// @param basis the basis.
    /// @return the measure.
    /// @throws NullPointerException if `basis` is `null`.
    public static Measure<Double> dv01(final InterestRateBasis basis) {
        return dv01(YieldKind.CONVENTION, Objects.requireNonNull(basis, "basis"));
    }

    /// Returns the yield-based DV01 at the yield of a kind, on a basis (R-17).
    ///
    /// @param kind  the yield's kind.
    /// @param basis the basis, or `null` for the instrument's.
    /// @return the measure.
    /// @throws NullPointerException if `kind` is `null`.
    public static Measure<Double> dv01(final YieldKind kind,
            final @Nullable InterestRateBasis basis) {
        return new YieldRiskMeasure(YieldRiskMeasure.Risk.DV01, kind, basis);
    }
}
