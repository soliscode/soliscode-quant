/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.rate.InterestRateBasis;

/// A measure the engine computes (F-001 requirements R-10, design sections 7 and 19.8), whose value is a `T`. Each
/// has one meaning, which [Measures] states for its constants and factories. A measure is a record: its kind, and
/// for a yield measure its [YieldKind] and basis, are its components, so two measures are equal only when all of
/// them are, and an [Analysis] looks each up by that equality.
///
/// Amounts are in the units of the instrument's cash flows (per 100 of notional for a bond of the library's default
/// notional), in its currency; rates and spreads are decimals (0.05 is 5%); durations are in years, convexities in
/// years², and lives in years on the curve's day count.
///
/// @param <T> the type of the measure's value.
public sealed interface Measure<T> permits Measure.ValueMeasure, Measure.DateMeasure, Measure.YieldMeasure,
        Measure.RedemptionDateMeasure, Measure.RedemptionPriceMeasure, Measure.YieldRiskMeasure,
        Measure.KeyRateMeasure {

    /// Returns the type of the measure's value.
    ///
    /// @return the type.
    Class<T> getValueType();

    /// Returns the measure's name, as messages name it: its constant's name in [Measures], with its basis where it
    /// has one of its own.
    ///
    /// @return the name.
    String getName();

    /// The name of a yield measure: its constant's, with its basis where it has one.
    private static String named(final String name, final @Nullable InterestRateBasis basis) {
        return basis == null ? name : name + "(" + basis + ")";
    }

    /// A measure whose value is a number with no basis of its own.
    ///
    /// @param kind which.
    record ValueMeasure(ValueKind kind) implements Measure<Double> {

        /// Makes the measure.
        ///
        /// @param kind which.
        /// @throws NullPointerException if `kind` is `null`.
        public ValueMeasure {
            Objects.requireNonNull(kind, "kind");
        }

        @Override
        public Class<Double> getValueType() {
            return Double.class;
        }

        @Override
        public String getName() {
            return kind.name();
        }

        /// The measures of this form, each defined by its constant in [Measures].
        public enum ValueKind {
            /// [Measures#PRICE].
            PRICE,
            /// [Measures#PRICE_TO_WORST].
            PRICE_TO_WORST,
            /// [Measures#PRESENT_VALUE].
            PRESENT_VALUE,
            /// [Measures#ACCRUED].
            ACCRUED,
            /// [Measures#DISCOUNT_MARGIN].
            DISCOUNT_MARGIN,
            /// [Measures#PAR_RATE].
            PAR_RATE,
            /// [Measures#Z_SPREAD].
            Z_SPREAD,
            /// [Measures#OAS].
            OAS,
            /// [Measures#Z_SPREAD_DURATION].
            Z_SPREAD_DURATION,
            /// [Measures#Z_SPREAD_CONVEXITY].
            Z_SPREAD_CONVEXITY,
            /// [Measures#OAS_DURATION].
            OAS_DURATION,
            /// [Measures#OAS_CONVEXITY].
            OAS_CONVEXITY,
            /// [Measures#EFFECTIVE_DURATION].
            EFFECTIVE_DURATION,
            /// [Measures#EFFECTIVE_CONVEXITY].
            EFFECTIVE_CONVEXITY,
            /// [Measures#EFFECTIVE_DV01].
            EFFECTIVE_DV01,
            /// [Measures#VEGA].
            VEGA,
            /// [Measures#AVERAGE_LIFE].
            AVERAGE_LIFE,
            /// [Measures#MAXIMUM_LIFE].
            MAXIMUM_LIFE
        }
    }

    /// A measure whose value is a date with no basis.
    ///
    /// @param kind which.
    record DateMeasure(DateKind kind) implements Measure<LocalDate> {

        /// Makes the measure.
        ///
        /// @param kind which.
        /// @throws NullPointerException if `kind` is `null`.
        public DateMeasure {
            Objects.requireNonNull(kind, "kind");
        }

        @Override
        public Class<LocalDate> getValueType() {
            return LocalDate.class;
        }

        @Override
        public String getName() {
            return kind.name();
        }

        /// The measures of this form, each defined by its constant in [Measures].
        public enum DateKind {
            /// [Measures#Z_SPREAD_REDEMPTION_DATE].
            Z_SPREAD_REDEMPTION_DATE
        }
    }

    /// A yield: [Measures#YIELD] or [Measures#YIELD_TO_WORST], on the instrument's yield basis or one of its own.
    ///
    /// @param kind  the yield's kind.
    /// @param basis the basis, or `null` for the instrument's.
    record YieldMeasure(YieldKind kind, @Nullable InterestRateBasis basis) implements Measure<Double> {

        /// Makes the measure.
        ///
        /// @param kind  the yield's kind.
        /// @param basis the basis, or `null` for the instrument's.
        /// @throws NullPointerException if `kind` is `null`.
        public YieldMeasure {
            Objects.requireNonNull(kind, "kind");
        }

        @Override
        public Class<Double> getValueType() {
            return Double.class;
        }

        @Override
        public String getName() {
            return named(kind == YieldKind.CONVENTION ? "YIELD" : "YIELD_TO_WORST", basis);
        }
    }

    /// The date a yield prices to: [Measures#REDEMPTION_DATE] or [Measures#WORST_DATE].
    ///
    /// @param kind  the yield's kind.
    /// @param basis the yield's basis, or `null` for the instrument's.
    record RedemptionDateMeasure(YieldKind kind, @Nullable InterestRateBasis basis) implements Measure<LocalDate> {

        /// Makes the measure.
        ///
        /// @param kind  the yield's kind.
        /// @param basis the yield's basis, or `null` for the instrument's.
        /// @throws NullPointerException if `kind` is `null`.
        public RedemptionDateMeasure {
            Objects.requireNonNull(kind, "kind");
        }

        @Override
        public Class<LocalDate> getValueType() {
            return LocalDate.class;
        }

        @Override
        public String getName() {
            return named(kind == YieldKind.CONVENTION ? "REDEMPTION_DATE" : "WORST_DATE", basis);
        }
    }

    /// What is paid at the date a yield prices to: [Measures#REDEMPTION_PRICE] or [Measures#WORST_PRICE].
    ///
    /// @param kind  the yield's kind.
    /// @param basis the yield's basis, or `null` for the instrument's.
    record RedemptionPriceMeasure(YieldKind kind, @Nullable InterestRateBasis basis) implements Measure<Double> {

        /// Makes the measure.
        ///
        /// @param kind  the yield's kind.
        /// @param basis the yield's basis, or `null` for the instrument's.
        /// @throws NullPointerException if `kind` is `null`.
        public RedemptionPriceMeasure {
            Objects.requireNonNull(kind, "kind");
        }

        @Override
        public Class<Double> getValueType() {
            return Double.class;
        }

        @Override
        public String getName() {
            return named(kind == YieldKind.CONVENTION ? "REDEMPTION_PRICE" : "WORST_PRICE", basis);
        }
    }

    /// A yield-based risk measure (R-17): [Measures#MODIFIED_DURATION], [Measures#MODIFIED_CONVEXITY] or
    /// [Measures#DV01], at the yield or the yield to worst.
    ///
    /// @param risk  which.
    /// @param kind  the yield's kind.
    /// @param basis the yield's basis, or `null` for the instrument's.
    record YieldRiskMeasure(Risk risk, YieldKind kind, @Nullable InterestRateBasis basis) implements Measure<Double> {

        /// Makes the measure.
        ///
        /// @param risk  which.
        /// @param kind  the yield's kind.
        /// @param basis the yield's basis, or `null` for the instrument's.
        /// @throws NullPointerException if `risk` or `kind` is `null`.
        public YieldRiskMeasure {
            Objects.requireNonNull(risk, "risk");
            Objects.requireNonNull(kind, "kind");
        }

        @Override
        public Class<Double> getValueType() {
            return Double.class;
        }

        @Override
        public String getName() {
            return named(kind == YieldKind.CONVENTION ? risk.name() : risk.name() + "_TO_WORST", basis);
        }

        /// The yield-based risk measures, each defined by its constant in [Measures].
        public enum Risk {
            /// [Measures#MODIFIED_DURATION].
            MODIFIED_DURATION,
            /// [Measures#MODIFIED_CONVEXITY].
            MODIFIED_CONVEXITY,
            /// [Measures#DV01].
            DV01
        }
    }

    /// A measure whose value is the key-rate DV01s, [KeyRateDv01s].
    ///
    /// @param kind which.
    record KeyRateMeasure(KeyRateKind kind) implements Measure<KeyRateDv01s> {

        /// Makes the measure.
        ///
        /// @param kind which.
        /// @throws NullPointerException if `kind` is `null`.
        public KeyRateMeasure {
            Objects.requireNonNull(kind, "kind");
        }

        @Override
        public Class<KeyRateDv01s> getValueType() {
            return KeyRateDv01s.class;
        }

        @Override
        public String getName() {
            return kind.name();
        }

        /// The measures of this form, each defined by its constant in [Measures].
        public enum KeyRateKind {
            /// [Measures#KEY_RATE_DV01].
            KEY_RATE_DV01
        }
    }
}
