/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.time.Dates;
import com.soliscode.quant.time.Frequency;

/// Represents a rate of interest that floats on an benchmark rate. The rate is a multiplier times the underlying
/// benchmark rate, plus a spread. The rate may be constrained by a minimum (*i.e.* floor) and maximum (*i.e.* cap)
/// value that it can be, regardless of the benchmark rate. In some cases the rate is based upon a percentage of the
/// benchmark rate. This class supports a fixed spread value, a multiplier on the benchmark rate, or both in
/// combination.
///
/// @author evanbergstrom
/// @since 1.0.0

public final class FloatingRate extends InterestRate {

    private final String benchmarkSymbol;
    private final double multiplier;
    private final double spread;
    private final Frequency resetFrequency;
    private final Optional<Double> rateCap;
    private final Optional<Double> rateFloor;

    /// Fields constructor for `FloatingRate` objects.
    ///
    /// @param benchmarkSymbolArg the symbol for the benchmark rate that this rate is floating on.
    /// @param multiplierArg a multiplier of the benchmark rate.
    /// @param spreadArg a fixed spread value added to the benchmark rate.
    /// @param basis the interest rate basis for the rate.
    /// @param resetFrequencyArg the frequency of rate resets.
    /// @param rateCapArg the maximum value the rate can be.
    /// @param rateFloorArg the minimum value the rate can be.
    /// @throws NullPointerException if the `benchmarkSymbol`, `basis`, `resetFrequency`, `rateCap`, or `rateFloor`
    ///         arguments are null.

    public FloatingRate(final String benchmarkSymbolArg, final double multiplierArg, final double spreadArg,
            final InterestRateBasis basis, final Frequency resetFrequencyArg, final Optional<Double> rateCapArg,
            final Optional<Double> rateFloorArg) {
        super(basis);
        Preconditions.notNull(benchmarkSymbolArg, "benchmarkSymbol");
        Preconditions.notNull(resetFrequencyArg, "resetFrequency");
        Preconditions.notNull(rateCapArg, "rateCap");
        Preconditions.notNull(rateFloorArg, "rateFloor");
        this.benchmarkSymbol = benchmarkSymbolArg;
        this.multiplier = multiplierArg;
        this.spread = spreadArg;
        this.resetFrequency = resetFrequencyArg;
        this.rateCap = rateCapArg;
        this.rateFloor = rateFloorArg;
    }

    /// Copy constructor for `FloatingRate` objects.
    ///
    /// @param other the floating rate object to copy.

    public FloatingRate(final FloatingRate other) {
        super(other);
        this.benchmarkSymbol = other.benchmarkSymbol;
        this.multiplier = other.multiplier;
        this.spread = other.spread;
        this.resetFrequency = other.resetFrequency;
        this.rateCap = other.rateCap;
        this.rateFloor = other.rateFloor;
    }

    /// Computes a hash code.
    ///
    /// @return the hash code.

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(benchmarkSymbol, multiplier, spread, resetFrequency, rateCap, rateFloor);
        return result;
    }

    /// The equality comparison for all instances of `FixedRate`.
    ///
    ///@return `true` if the arguments are equal to each other and `false` otherwise.

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof FloatingRate other)) {
            return false;
        }
        return Objects.equals(benchmarkSymbol, other.benchmarkSymbol)
                && Double.doubleToLongBits(multiplier) == Double.doubleToLongBits(other.multiplier)
                && Double.doubleToLongBits(spread) == Double.doubleToLongBits(other.spread)
                && resetFrequency == other.resetFrequency && Objects.equals(rateCap, other.rateCap)
                && Objects.equals(rateFloor, other.rateFloor);
    }

    /// Gets a string representation of a `FixedRate` object.
    ///
    /// @return a string representation of the object.

    @Override
    public String toString() {
        return FloatingRate.class.getSimpleName() + " [basis=" + getBasis() + ", benchmarkl=" + benchmarkSymbol
                + ", multiplier=" + multiplier + ", spread=" + spread + ", reset=" + resetFrequency
                + (rateCap.isPresent() ? ", rateCap=" + rateCap : "")
                + (rateFloor.isPresent() ? ", rateFloor=" + rateFloor : "")
                + "]";
    }

    /// Computes the average fixed rate over a time period for this floating rate based upon the
    /// benchmark rates and the reset frequency.
    ///
    /// @param benchmarkRatePath the benchmark rate over the time period.
    /// @param startDate the beginning of the time period.
    /// @param endDate the end of the time period.
    /// @return the average fixed rate.
    /// @throws NullPointerException if the `benchmarkRatePath`, `startDate`, or `endDate` are null.

    public FixedRate toAverageFixedRate(final BenchmarkRates benchmarkRatePath, final LocalDate startDate,
            final LocalDate endDate) {
        double weightedTotalRate = 0.0;
        double totalWeight = 0.0;
        LocalDate resetDate = startDate;
        LocalDate nextResetDate = resetDate.plus(resetFrequency.getPeriod());
        double rate = getAnnualRate(benchmarkRatePath, resetDate);
        while (nextResetDate.isBefore(endDate)) {
            double periodLength = getBasis().getDayCount().yearFraction(resetDate, nextResetDate);
            weightedTotalRate += rate * periodLength;
            totalWeight += periodLength;

            resetDate = nextResetDate;
            nextResetDate = resetDate.plus(resetFrequency.getPeriod());
            rate = getAnnualRate(benchmarkRatePath, resetDate);
        }
        double periodLength = getBasis().getDayCount().yearFraction(resetDate, Dates.min(endDate, nextResetDate));
        weightedTotalRate += rate * periodLength;
        totalWeight += periodLength;

        double weightedAverageRate = weightedTotalRate / totalWeight;
        return new FixedRate(weightedAverageRate, getBasis());
    }

    /// Calculates the interest rate from the benchmark rate for a reset date: the multiplier times the benchmark
    /// rate, plus the spread, then no more than the cap, then no less than the floor. The floor is applied last, so it
    /// wins over a cap below it.
    ///
    /// @param benchmarkRatePath the benchmark rates.
    /// @param resetDate the reset date to calculate the rate for.
    /// @return the annual rate for the reset date.

    public double getAnnualRate(final BenchmarkRates benchmarkRatePath, final LocalDate resetDate) {
        double rate = multiplier * benchmarkRatePath.getAtDate(resetDate) + spread;
        if (rateCap.isPresent()) {
            rate = Math.min(rate, rateCap.get());
        }
        if (rateFloor.isPresent()) {
            rate = Math.max(rate, rateFloor.get());
        }
        return rate;
    }

    /// Gets the symbol for the benchmark rate that this rate is floating on.
    ///
    /// @return the benchmark rate symbol.

    public String getBenchmarkSymbol() {
        return benchmarkSymbol;
    }

    /// Gets the multiplier to apply to the benchmark rate.
    ///
    /// @return the rate multiplier.

    public double getMultiplier() {
        return multiplier;
    }

    /// Gets the spread o apply to the benchmark rate.
    ///
    /// @return the spread.

    public double getSpread() {
        return spread;
    }

    /// Gets the frequency oof the rate resets.
    ///
    /// @return the rate reset frequency.

    public Frequency getResetFrequency() {
        return resetFrequency;
    }

    /// Gets the cap (*i.e.* maximum value) for the resulting rate.
    ///
    /// @return the rate cap.

    public Optional<Double> getRateCap() {
        return rateCap;
    }

    /// Gets the floor (*i.e.* minimum value) for the resulting rate.
    ///
    /// @return the rate floor.

    public Optional<Double> getRateFloor() {
        return rateFloor;
    }
}
