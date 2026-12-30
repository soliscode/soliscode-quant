/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;

import com.soliscode.quant.model.IndexPath;

/// Which level of an index applies to a day (F-002 requirements R-23): of which months, and how it is interpolated
/// between them.
///
/// A caller may implement it for a rule the library does not have. It should be an immutable value with an `equals` of
/// its own.
public interface IndexReference {

    /// Returns the reference level for a day.
    ///
    /// @param index    the index.
    /// @param date     the day.
    /// @param rounding how the level is rounded ([IndexRounding#level()]).
    /// @return the level.
    /// @throws com.soliscode.quant.model.MissingFactorException if the index has no level for a month it needs.
    double level(IndexPath index, LocalDate date, IndexRounding rounding);
}
