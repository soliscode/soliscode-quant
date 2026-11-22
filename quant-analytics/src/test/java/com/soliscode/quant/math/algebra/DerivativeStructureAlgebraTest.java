/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests for DerivativeStructureAlgebra")
public class DerivativeStructureAlgebraTest {
    private static final double TOLERANCE = 0.0000000001;
    private Algebra<DerivativeStructure> alg = new DerivativeStructureAlgebra();

    private DerivativeStructure valueOf(final Double x) {
        return new DSFactory(1, 2).variable(0, x);
    }

    // Addition Tests

    @ParameterizedTest(name = "Test Double[{0}] + Double[{1}] = {2}")
    @CsvSource({
        "0.0, 0.0, 0.0",
        "1.0, 1.0, 2.0",
        "-1.0, 4.0, 3.0",
        "2.0, -4.0, -2.0",
        "-1.0, -4.0, -5.0"
    })
    public void testAddObjectObject(final double x, final double y, final double sum) {
        assertEquals(sum, alg.add(valueOf(x), valueOf(y)).getValue());
    }

    @ParameterizedTest(name = "Test Double[{0}] + {1} = {2}")
    @CsvSource({
        "0.0, 0.0, 0.0",
        "1.0, 1.0, 2.0",
        "-1.0, 4.0, 3.0",
        "2.0, -4.0, -2.0",
        "-1.0, -4.0, -5.0"
    })
    public void testAddObjectDouble(final double x, final double y, final double sum) {
        assertEquals(sum, alg.add(valueOf(x), y).getValue());
    }

    @ParameterizedTest(name = "Test {0} + Double[{1}] = {2}")
    @CsvSource({
        "0.0, 0.0, 0.0",
        "1.0, 1.0, 2.0",
        "-1.0, 4.0, 3.0",
        "2.0, -4.0, -2.0",
        "-1.0, -4.0, -5.0"
    })
    public void testAddDoubleObject(final double x, final double y, final double sum) {
        assertEquals(sum, alg.add(x, valueOf(y)).getValue());
    }

    // Subtraction Tests

    @ParameterizedTest(name = "Test Double[{0}] - Double[{1}] = {2}")
    @CsvSource({
        "0.0, 0.0, 0.0",
        "1.0, 1.0, 0.0",
        "-1.0, 4.0, -5.0",
        "2.0, -4.0, 6.0",
        "-1.0, -4.0, 3.0"
    })
    public void testSubtractObjectObject(final double x, final double y, final double sum) {
        assertEquals(sum, alg.subtract(valueOf(x), valueOf(y)).getValue());
    }

    @ParameterizedTest(name = "Test Double[{0}] - {1} = {2}")
    @CsvSource({
        "0.0, 0.0, 0.0",
        "1.0, 1.0, 0.0",
        "-1.0, 4.0, -5.0",
        "2.0, -4.0, 6.0",
        "-1.0, -4.0, 3.0"
    })
    public void testSubtractObjectDouble(final double x, final double y, final double sum) {
        assertEquals(sum, alg.subtract(valueOf(x), y).getValue());
    }

    @ParameterizedTest(name = "Test {0} - Double[{1}] = {2}")
    @CsvSource({
        "0.0, 0.0, 0.0",
        "1.0, 1.0, 0.0",
        "-1.0, 4.0, -5.0",
        "2.0, -4.0, 6.0",
        "-1.0, -4.0, 3.0"
    })
    public void testSubtractDoubleObject(final double x, final double y, final double sum) {
        assertEquals(sum, alg.subtract(x, valueOf(y)).getValue());
    }

    // Multiplication Tests

    @ParameterizedTest(name = "Test Double[{0}] * Double[{1}] = {2}")
    @CsvSource({
        "0, 0, 0",
        "1, 1, 1",
        "-1, 4,-4",
        "2, -4, -8",
        "-1, -4, 4"
    })
    public void testMultiplyObjectObject(final double x, final double y, final double sum) {
        assertEquals(sum, alg.multiply(valueOf(x), valueOf(y)).getValue());
    }

    @ParameterizedTest(name = "Test Double[{0}] +* {1} = {2}")
    @CsvSource({
        "0, 0, 0",
        "1, 1, 1",
        "-1, 4,-4",
        "2, -4, -8",
        "-1, -4, 4"
    })
    public void testMultiplyObjectDouble(final double x, final double y, final double sum) {
        assertEquals(sum, alg.multiply(valueOf(x), y).getValue());
    }

    @ParameterizedTest(name = "Test {0} * Double[{1}] = {2}")
    @CsvSource({
        "0, 0, 0",
        "1, 1, 1",
        "-1, 4,-4",
        "2, -4, -8",
        "-1, -4, 4"
    })
    public void testMultiplyDoubleObject(final double x, final double y, final double sum) {
        assertEquals(sum, alg.multiply(x, valueOf(y)).getValue());
    }

    // Division Tests

    @ParameterizedTest(name = "Test Double[{0}] / Double[{1}] = {2}")
    @CsvSource({
        "0, 1, 0",
        "1, 1, 1",
        "-1, 4, -0.25",
        "2, -4, -.5",
        "-1, -4, 0.25"
    })
    public void testDivideObjectObject(final double x, final double y, final double sum) {
        assertEquals(sum, alg.divide(valueOf(x), valueOf(y)).getValue());
    }

    @ParameterizedTest(name = "Test Double[{0}] / {1} = {2}")
    @CsvSource({
        "0, 1, 0",
        "1, 1, 1",
        "-1, 4, -0.25",
        "2, -4, -.5",
        "-1, -4, 0.25"
    })
    public void testDivideObjectDouble(final double x, final double y, final double sum) {
        assertEquals(sum, alg.divide(valueOf(x), y).getValue());
    }

    @ParameterizedTest(name = "Test {0} / Double[{1}] = {2}")
    @CsvSource({
        "0, 1, 0",
        "1, 1, 1",
        "-1, 4, -0.25",
        "2, -4, -.5",
        "-1, -4, 0.25"
    })
    public void testDivideDoubleObject(final double x, final double y, final double sum) {
        assertEquals(sum, alg.divide(x, valueOf(y)).getValue());
    }

    // Power Tests

    @ParameterizedTest(name = "Test Double[{0}] ^ Double[{1}] = {2}")
    @CsvSource({
        "1.0, 0.0, 1.0",
        "2.0, 3.0, 8.0",
        "2.0, -1.0, 0.5"
    })
    public void testPowObjectObject(final double x, final double y, final double power) {
        assertEquals(power, alg.pow(valueOf(x), valueOf(y)).getValue(), TOLERANCE);
    }

    @ParameterizedTest(name = "Test Double[{0}] ^ {1} = {2}")
    @CsvSource({
        "1.0, 0.0, 1.0",
        "2.0, 3.0, 8.0",
        "2.0, -1.0, 0.5",
        "-2.0, -2.0, 0.25"
    })
    public void testPowObjectDouble(final double x, final double y, final double power) {
        assertEquals(power, alg.pow(valueOf(x), y).getValue(), TOLERANCE);
    }

    @ParameterizedTest(name = "Test {0} ^ Double[{1}] = {2}")
    @CsvSource({
        "1.0, 0.0, 1.0",
        "2.0, 3.0, 8.0",
        "2.0, -1.0, 0.5"
    })
    public void testPowDoubleObject(final double x, final double y, final double power) {
        assertEquals(power, alg.pow(x, valueOf(y)).getValue(), TOLERANCE);
    }

    @ParameterizedTest(name = "Test {0} = 0.0")
    @CsvSource({
        "0.0", "-1.0", "1.0"
    })
    public void testZero(final double x) {
        assertEquals(Double.valueOf(0.0), alg.zero(valueOf(x)).getValue());
    }

    @ParameterizedTest(name = "Test {0} = Double[{0}]")
    @CsvSource({
        "0.0", "-1.0", "1.0"
    })
    public void testAsDouble(final double x) {
        assertEquals(Double.valueOf(x), alg.asDouble(valueOf(x)));
    }

    @ParameterizedTest(name = "Test abs[{0}] = {1}")
    @CsvSource({
        "0.0, 0.0",
        "-1.0, 1.0",
        "1.0, 1.0"
    })
    public void testAbs(final double x, final double abs) {
        assertEquals(abs, alg.abs(valueOf(x)).getValue());
    }

    @ParameterizedTest(name = "Test exp[{0}] = {1}")
    @CsvSource({
        "0.0, 1.0",
        "-1.0, 0.367879",
        "1.0, 2.718281"
    })
    public void testExp(final double x, final double exp) {
        assertEquals(exp, alg.exp(valueOf(x)).getValue(), 0.000001);
    }

    @ParameterizedTest(name = "Test log[{0}] = {1}")
    @CsvSource({
        "1.0, 0.0",
        "1.5, 0.405465"
    })
    public void testLog(final double x, final double log) {
        assertEquals(log, alg.log(valueOf(x)).getValue(), 0.000001);
    }

    @ParameterizedTest(name = "Test log10[{0}] = {1}")
    @CsvSource({
        "1.0, 0.0",
        "1.5, 0.176091"
    })
    public void testLog10(final double x, final double log10) {
        assertEquals(log10, alg.log10(valueOf(x)).getValue(), 0.000001);
    }

    @ParameterizedTest(name = "Test rint[{0}] = {1}")
    @CsvSource({
        "0.0, 0.0",
        "1.5, 2.0",
        "2.1, 2.0"
    })
    public void testRint(final double x, final double rint) {
        assertEquals(rint, alg.rint(valueOf(x)).getValue(), 0.000001);
    }

    @ParameterizedTest(name = "Test sqrt[{0}] = {1}")
    @CsvSource({
        "0.0, 0.0",
        "9.0, 3.0",
        "5.0, 2.236067"
    })
    public void testSqrt(final double x, final double sqrt) {
        assertEquals(sqrt, alg.sqrt(valueOf(x)).getValue(), 0.000001);
    }

    @ParameterizedTest(name = "Test cbrt[{0}] = {1}")
    @CsvSource({
        "0.0, 0.0",
        "8.0, 2.0",
        "5.0, 1.709975"
    })
    public void testCbrt(final double x, final double cbrt) {
        assertEquals(cbrt, alg.cbrt(valueOf(x)).getValue(), 0.000001);
    }

    @Test
    public void testNumericClass() {
        assertEquals(DerivativeStructure.class, alg.numericClass());
    }
}
