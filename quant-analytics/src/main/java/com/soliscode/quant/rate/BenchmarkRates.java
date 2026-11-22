/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.time.LocalDate;

/// The rate of a benchmark at each date: what a [FloatingRate] floats on.
///
/// A `com.soliscode.quant.model.RatePath` is one. The interface is in this package, not in `model`, so that `rate`
/// does not depend on `model`, which depends on `rate` (architecture.md section 3, #78). Its one method has the
/// shape of `FactorPath<Double>`'s, so a rate path implements it with nothing more.
@FunctionalInterface
public interface BenchmarkRates {

    /// Gets the benchmark's annual rate at a date.
    ///
    /// @param date the date to get the rate for.
    /// @return the rate at the date.
    Double getAtDate(LocalDate date);
}
