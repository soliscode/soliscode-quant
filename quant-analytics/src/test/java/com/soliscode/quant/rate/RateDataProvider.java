/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.util.stream.Stream;

import org.junit.jupiter.params.provider.Arguments;

import com.soliscode.quant.time.Frequency;

/**
 * Provides data for tests of rate calculations.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface RateDataProvider {

    /**
     * Tolerance for rate values.
     */
    double TOLERANCE = 0.000001;

    /**
     * Provides test data for rate calculation based upon simple compounding.
     * @return test data.
     */
    static Stream<Arguments> simpleRateTestCaseProvider() {
        Compounding simple = CompoundingMethod.SIMPLE;
        return Stream.of(
            //          (comp,   rate (R), years, frequency,
            //           compoundFactor, dC/dR,  d2C/dR2, discountFactor, dD/dR,     d2D/dR2)
            Arguments.of(simple, 0.00,     1.0,   Frequency.ANNUAL,
                         1.000000,       1.0,    0.0,     1.000000,       -1.000000,  2.000000),
            Arguments.of(simple, 0.00,     1.5,   Frequency.ANNUAL,
                         1.000000,       1.5,    0.0,     1.000000,       -1.500000,  4.500000),
            Arguments.of(simple, 0.00,     2.0,   Frequency.ANNUAL,
                         1.000000,       2.0,    0.0,     1.000000,       -2.000000,  8.000000),
            Arguments.of(simple, 0.03,     1.0,   Frequency.ANNUAL,
                         1.030000,       1.0,    0.0,     0.970874,       -0.942596,  1.830283),
            Arguments.of(simple, 0.03,     1.5,   Frequency.ANNUAL,
                         1.045000,       1.5,    0.0,     0.956938,       -1.373595,  3.943335),
            Arguments.of(simple, 0.03,     2.0,   Frequency.ANNUAL,
                         1.060000,       2.0,    0.0,     0.943396,       -1.779993,  6.716954),
            Arguments.of(simple, 0.05,     1.0,   Frequency.ANNUAL,
                         1.050000,       1.0,    0.0,     0.952381,       -0.907029,  1.727675),
            Arguments.of(simple, 0.05,     1.5,   Frequency.ANNUAL,
                         1.075000,       1.5,    0.0,     0.930233,       -1.297999,  3.622323),
            Arguments.of(simple, 0.05,     2.0,   Frequency.ANNUAL,
                         1.100000,       2.0,    0.0,     0.909091,       -1.652893,  6.010518),
            Arguments.of(simple, 0.10,     1.0,   Frequency.ANNUAL,
                         1.100000,       1.0,    0.0,     0.909091,       -0.826446,  1.502630),
            Arguments.of(simple, 0.10,     1.5,   Frequency.ANNUAL,
                         1.150000,       1.5,    0.0,     0.869565,       -1.134216,  2.958823),
            Arguments.of(simple, 0.10,     2.0,   Frequency.ANNUAL,
                         1.200000,       2.0,    0.0,     0.833334,       -1.388889,  4.629630),
            Arguments.of(simple, 0.05,     1.0,   Frequency.SEMIANNUAL,
                         1.050000,       1.0,    0.0,     0.952381,       -0.907029,  1.727675),
            Arguments.of(simple, 0.05,     1.5,   Frequency.SEMIANNUAL,
                         1.075000,       1.5,    0.0,     0.930233,       -1.297999,  3.622323),
            Arguments.of(simple, 0.05,     2.0,   Frequency.SEMIANNUAL,
                         1.100000,       2.0,    0.0,     0.909091,       -1.652893,  6.010518),
            Arguments.of(simple, 0.05,     1.0,   Frequency.MONTHLY,
                         1.050000,       1.0,    0.0,     0.952381,       -0.907029,  1.727675),
            Arguments.of(simple, 0.05,     1.5,   Frequency.MONTHLY,
                         1.075000,       1.5,    0.0,     0.930233,       -1.297999,  3.622323),
            Arguments.of(simple, 0.05,     2.0,   Frequency.MONTHLY,
                         1.100000,       2.0,    0.0,     0.909091,       -1.652893,  6.010518)
        );
    }

    /**
     * Provides test data for rate calculation based upon periodic compounding.
     * @return test data.
     */
    static Stream<Arguments> periodicRateTestCaseProvider() {
        Compounding periodic = CompoundingMethod.PERIODIC;
        return Stream.of(
            //          (comp,     rate (R), years, frequency,
            //           compoundFactor, dC/dR,     d2C/dR2,     discountFactor, dD/dR,     d2D/dR2)
            Arguments.of(periodic, 0.00,     1.0,   Frequency.ANNUAL,
                         1.000000,        1.000000,  0.000000,   1.000000,       -1.000000,  2.000000),
            Arguments.of(periodic, 0.05,     0.5,   Frequency.SEMIANNUAL,
                         1.025000,        0.500000,  0.000000,   0.975610,       -0.475907,  0.464300),
            Arguments.of(periodic, 0.05,     1.0,   Frequency.SEMIANNUAL,
                         1.050625,        1.025000,  0.500000,   0.951814,       -0.928599,  1.358926),
            Arguments.of(periodic, 0.05,     3.0,   Frequency.SEMIANNUAL,
                         1.159693,        3.394225,  8.278597,   0.862297,       -2.523796,  8.617839),
            Arguments.of(periodic, 0.05,     5.0,   Frequency.SEMIANNUAL,
                         1.280085,        6.244315, 27.414065,   0.781198,       -3.810724, 20.447787),
            Arguments.of(periodic, -1.5,     0.5,   Frequency.ANNUAL,
                         0.250000,        0.500000,  0.000000,   4.000000,       -8.000000, 32.000000),
            Arguments.of(periodic, -0.05,    1.0,   Frequency.SEMIANNUAL,
                         0.950625,        0.975000,  0.500000,   1.051940,       -1.078912,  1.659865),
            Arguments.of(periodic, -0.05,   -1.0,   Frequency.SEMIANNUAL,
                         1.051940,       -1.078912,  1.659865,   0.950625,        0.975000,  0.500000)
        );
    }

    /**
     * Provides test data for rate calculations for all compounding types.
     *
     * @return test data.
     */
    static Stream<Arguments> rateTestCaseProvider() {
        return Stream.concat(simpleRateTestCaseProvider(), periodicRateTestCaseProvider());
    }

    /**
     * Provides the rows of {@link #rateTestCaseProvider()} whose rate is the one the compound factor implies. It
     * leaves out a periodic row compounded simply, where 1 + r/n is negative and the time is less than one period
     * (0 &lt; nt &lt; 1), whose factor is zero or more: a periodic rate gives the same factor, and
     * {@link Compounding#impliedRate} returns that one (#41).
     *
     * @return test data.
     */
    static Stream<Arguments> invertibleRateTestCaseProvider() {
        return rateTestCaseProvider().filter(RateDataProvider::isInvertible);
    }

    /**
     * Provides the rows of {@link #periodicRateTestCaseProvider()} that {@link #invertibleRateTestCaseProvider()}
     * keeps.
     *
     * @return test data.
     */
    static Stream<Arguments> invertiblePeriodicRateTestCaseProvider() {
        return periodicRateTestCaseProvider().filter(RateDataProvider::isInvertible);
    }

    private static boolean isInvertible(final Arguments arguments) {
        final Object[] row = arguments.get();
        if (row[0] != CompoundingMethod.PERIODIC) {
            return true;
        }
        final double rate = (Double) row[1];
        final double years = (Double) row[2];
        final double n = ((Frequency) row[3]).getTimesPerYear();
        final double periods = n * years;
        final double factor = (Double) row[4];
        return !(1.0 + rate / n < 0.0 && periods > 0.0 && periods < 1.0 && factor >= 0.0);
    }
}
