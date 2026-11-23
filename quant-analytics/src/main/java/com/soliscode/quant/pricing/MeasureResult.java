/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/// One measure's result in an [Analysis] (F-001 requirements R-30, R-31): its value, or why it has none.
///
/// @param <T> the type of the measure's value.
public sealed interface MeasureResult<T> permits MeasureResult.Value, MeasureResult.Failure {

    /// Returns whether the result is a value.
    ///
    /// @return `true` for a [Value], `false` for a [Failure].
    boolean isValue();

    /// A measure's value.
    ///
    /// @param <T>   the type of the value.
    /// @param value the value.
    record Value<T>(T value) implements MeasureResult<T> {

        /// Makes a value.
        ///
        /// @param value the value.
        /// @throws NullPointerException if `value` is `null`.
        public Value {
            Objects.requireNonNull(value, "value");
        }

        @Override
        public boolean isValue() {
            return true;
        }
    }

    /// Why a measure has no value (F-001 requirements R-31).
    ///
    /// @param <T>     the type the measure's value would have had.
    /// @param kind    why.
    /// @param message what went wrong, naming the measure.
    /// @param cause   the exception that the calculation threw, or `null` where there was none.
    record Failure<T>(MeasureErrorKind kind, String message, @Nullable Throwable cause) implements MeasureResult<T> {

        /// Makes an error.
        ///
        /// @param kind    why.
        /// @param message what went wrong.
        /// @param cause   the exception thrown, or `null`.
        /// @throws NullPointerException if `kind` or `message` is `null`.
        public Failure {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(message, "message");
        }

        /// Returns the exception that the calculation threw.
        ///
        /// @return the cause, or empty where there was none.
        public Optional<Throwable> getCause() {
            return Optional.ofNullable(cause);
        }

        @Override
        public boolean isValue() {
            return false;
        }
    }
}
