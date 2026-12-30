/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Optional;

/// The builder of an instrument that embedded options are built into: what an option's builder, and its exercise
/// style's builder, read from it for their defaults. Every `com.soliscode.quant.instrument.Bond.Builder` is one.
///
/// The options' builders are bound to this interface, not to the bond's builder, so that `option` does not depend
/// on `instrument` or `market`, which use the options (architecture.md section 3, #78). A caller's own option
/// builder may bind its parent to the bond's builder to read any other of the bond's settings, such as its market.
public interface OptionHostBuilder {

    /// Gets the instrument's maturity date, if it has been set: the default expiration date of an exercise style.
    ///
    /// @return the maturity date, or `Optional.empty()` if it has not been set.
    Optional<LocalDate> getMaturityDate();

    /// Gets the instrument's original notional, if it has been set: its size is the default price of a call or a put,
    /// and the default amount of a partial call.
    ///
    /// @return the original notional, or `Optional.empty()` if it has not been set.
    Optional<Double> getOriginalNotional();

    /// Gets the default number of days of notice for a call: those of the instrument's market, or of the default
    /// bond market when no market has been set. An exercise style that is given no notice days takes these. The
    /// value is not negative: a style built on a host that gives a negative one is refused with an
    /// `IllegalArgumentException` naming `noticeDays`.
    ///
    /// @return the default call notice days.
    int getDefaultCallNoticeDays();
}
