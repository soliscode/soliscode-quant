/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.time.LocalDate;
import java.util.function.Function;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.rate.InterestRateBases;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for RateCurve")
class RateCurveTest {

    @Test
    @DisplayName("Supports flat rate curves")
    void testSupportForFlatRateCurve() {
        ZeroRateCurve curve = new ZeroRateCurve.Builder()
            .addPoint(1.0, 2.0)
            .setBaseDate(LocalDate.now())
            .build();

        assertEquals(2.0, curve.getAtYear(0.5));
        assertEquals(2.0, curve.getAtYear(1.0));
        assertEquals(2.0, curve.getAtYear(1.5));
    }

    ZeroRateCurve buildSimpleRateCurve() {
        Curve.Builder curveBuilder = new DiscreteCurve.Builder().setInterpolation(InterpolationMethods.LINEAR);
        ZeroRateCurve curve = new ZeroRateCurve.Builder(curveBuilder)
            .setBaseDate(LocalDate.of(2023, 5, 15))
            .setBasis(InterestRateBases.US_MUNI_BOND)
            .addPoint(1.0, 2.0)
            .addPoint(2.0, 4.0)
            .addPoint(3.0, 6.0)
            .build();
        return curve;
    }

    @Test
    @DisplayName("Supports flat rate curves")
    void testGetAtYearWithLinearInterpolation() {
        ZeroRateCurve curve = buildSimpleRateCurve();
        assertEquals(3.0, curve.getAtYear(1.5));
        assertEquals(4.0, curve.getAtYear(2.0));
        assertEquals(5.0, curve.getAtYear(2.5));
    }

    @Test
    @DisplayName("Supports flat rate curves")
    void testGetAtDateWithLinearInterpolation() {
        ZeroRateCurve curve = buildSimpleRateCurve();
        assertEquals(3.0, curve.getAtDate(LocalDate.of(2024, 11, 15)));
        assertEquals(4.0, curve.getAtDate(LocalDate.of(2025, 5, 15)));
        assertEquals(5.0, curve.getAtDate(LocalDate.of(2025, 11, 15)));
    }

    @Test
    @DisplayName("Can be used as a Year Function")
    void testAsYearFunction() {
        ZeroRateCurve curve = buildSimpleRateCurve();
        Function<Double, Double> function = curve.asAtYearFunction();
        assertEquals(3.0, function.apply(1.5));
        assertEquals(4.0, function.apply(2.0));
        assertEquals(5.0, function.apply(2.5));
    }

    @Test
    @DisplayName("Can be used as a Date Function")
    void testAsDateFunction() {
        ZeroRateCurve curve = buildSimpleRateCurve();
        Function<LocalDate, Double> function = curve.asAtDateFunction();
        assertEquals(3.0, function.apply(LocalDate.of(2024, 11, 15)));
        assertEquals(4.0, function.apply(LocalDate.of(2025, 5, 15)));
        assertEquals(5.0, function.apply(LocalDate.of(2025, 11, 15)));
    }

    @Test
    @DisplayName("Can create a copy with a different basis")
    void testWithBasis() {
        ZeroRateCurve curve = buildSimpleRateCurve();
        ZeroRateCurve curveWithNewBasis = curve.withBasis(InterestRateBases.US_TREASURY_BOND);
        assertEquals(InterestRateBases.US_TREASURY_BOND, curveWithNewBasis.getBasis());
    }

    @Test
    @DisplayName("Can return the base date")
    void testGetBaseDate() {
        ZeroRateCurve curve = buildSimpleRateCurve();
        assertEquals(LocalDate.of(2023, 5, 15), curve.getBaseDate());
    }
}
