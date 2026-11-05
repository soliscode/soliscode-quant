/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.schedule;

/// Where a [PeriodicSchedule] puts the period left over when its dates do not divide into whole regular periods
/// (a stub), and whether that period is short or long.
///
/// The convention also says which end the regular dates are generated from: an initial stub leaves the regular
/// periods ending on the termination date (or the last regular date), so they are generated backward from it; a
/// final stub leaves them starting on the effective date (or the first regular date), so they are generated forward
/// from it. A short stub is the period left over; a long stub is that period joined to the regular period next to
/// it. These are the stub conventions of OpenGamma Strata's `StubConvention` and of the backward and forward
/// generation rules of QuantLib's `DateGeneration` (`Backward` gives an initial stub, `Forward` a final one), with
/// one difference: [#NONE] generates backward from the end, where Strata's generates forward from the start. The two
/// differ only where the roll convention depends on the anchor, such as end of month with the start at a month end
/// and the end not; use [#SHORT_FINAL] for Strata's dates there.
///
/// A stub set by an explicit first or last regular date ([PeriodicSchedule.Builder#setFirstRegularDate],
/// [PeriodicSchedule.Builder#setLastRegularDate]) is not a leftover period: it is the period from the effective
/// date to the first regular date, or from the last regular date to the termination date, whatever its length.
///
/// @author evanbergstrom
/// @since 0.1.1
public enum StubConvention {

    /// No stub: the regular periods must fill the schedule, or it is refused. The dates are generated backward from
    /// the end, as for an initial stub.
    NONE(true, false),

    /// A short initial stub: the dates are generated backward from the end, and the period left over at the start
    /// is the first period.
    SHORT_INITIAL(true, false),

    /// A long initial stub: the dates are generated backward from the end, and the period left over at the start is
    /// joined to the first regular period.
    LONG_INITIAL(true, true),

    /// A short final stub: the dates are generated forward from the start, and the period left over at the end is
    /// the last period.
    SHORT_FINAL(false, false),

    /// A long final stub: the dates are generated forward from the start, and the period left over at the end is
    /// joined to the last regular period.
    LONG_FINAL(false, true);

    /// The stub convention used when none is given: [#SHORT_INITIAL], an odd first period with the regular periods
    /// ending on the maturity date, as bond schedules here have always been generated.
    public static final StubConvention DEFAULT = SHORT_INITIAL;

    private final boolean backward;
    private final boolean longStub;

    StubConvention(final boolean backwardArg, final boolean longStubArg) {
        this.backward = backwardArg;
        this.longStub = longStubArg;
    }

    /// Whether the regular dates are generated backward from the end of the schedule.
    ///
    /// @return `true` for [#NONE] and the initial stubs, `false` for the final stubs
    public boolean isBackward() {
        return backward;
    }

    /// Whether a period left over is joined to the regular period next to it.
    ///
    /// @return `true` for [#LONG_INITIAL] and [#LONG_FINAL]
    public boolean isLong() {
        return longStub;
    }

    /// Whether a period may be left over at all.
    ///
    /// @return `false` for [#NONE], `true` for the others
    public boolean allowsStub() {
        return this != NONE;
    }
}
