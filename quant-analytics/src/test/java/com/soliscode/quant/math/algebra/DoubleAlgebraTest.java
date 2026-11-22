/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for Double Algebra")
public class DoubleAlgebraTest {

    private Algebra<Double> alg = new DoubleAlgebra();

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
        assertEquals(sum, alg.add(Double.valueOf(x), Double.valueOf(y)));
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
        assertEquals(sum, alg.add(Double.valueOf(x), y));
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
        assertEquals(sum, alg.add(x, Double.valueOf(y)));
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
        assertEquals(sum, alg.subtract(Double.valueOf(x), Double.valueOf(y)));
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
        assertEquals(sum, alg.subtract(Double.valueOf(x), y));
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
        assertEquals(sum, alg.subtract(x, Double.valueOf(y)));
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
        assertEquals(sum, alg.multiply(Double.valueOf(x), Double.valueOf(y)));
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
        assertEquals(sum, alg.multiply(Double.valueOf(x), y));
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
        assertEquals(sum, alg.multiply(x, Double.valueOf(y)));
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
        assertEquals(sum, alg.divide(Double.valueOf(x), Double.valueOf(y)));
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
        assertEquals(sum, alg.divide(Double.valueOf(x), y));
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
        assertEquals(sum, alg.divide(x, Double.valueOf(y)));
    }

    @ParameterizedTest(name = "1.0/ Double[{0}] = {1}")
    @CsvSource({
        "1.0, 1.0",
        "-1.0, -1.0",
        "4.0, 0.25",
        "-4.0, -.25"
    })
    // Reciprocal Tests
    public void testReciprocalDoubleObject(final double divisor, final double result) {
        assertEquals(result, alg.reciprocal(divisor));
    }

    // Power Tests

    @ParameterizedTest(name = "Test Double[{0}] ^ Double[{1}] = {2}")
    @CsvSource({
        "0.0, 0.0, 1.0",
        "1.0, 0.0, 1.0",
        "2.0, 3.0, 8.0",
        "2.0, -1.0, 0.5",
        "-2.0, -2.0, 0.25"
    })
    public void testPowObjectObject(final double x, final double y, final double power) {
        assertEquals(power, alg.pow(Double.valueOf(x), Double.valueOf(y)));
    }

    @ParameterizedTest(name = "Test Double[{0}] ^ {1} = {2}")
    @CsvSource({
        "0.0, 0.0, 1.0",
        "1.0, 0.0, 1.0",
        "2.0, 3.0, 8.0",
        "2.0, -1.0, 0.5",
        "-2.0, -2.0, 0.25"
    })
    public void testPowObjectDouble(final double x, final double y, final double power) {
        assertEquals(power, alg.pow(Double.valueOf(x), y));
    }

    @ParameterizedTest(name = "Test {0} ^ Double[{1}] = {2}")
    @CsvSource({
        "0.0, 0.0, 1.0",
        "1.0, 0.0, 1.0",
        "2.0, 3.0, 8.0",
        "2.0, -1.0, 0.5",
        "-2.0, -2.0, 0.25"
    })
    public void testPowDoubleObject(final double x, final double y, final double power) {
        assertEquals(power, alg.pow(x, Double.valueOf(y)));
    }

    @ParameterizedTest(name = "Test {0} = 0.0")
    @CsvSource({
        "0.0", "-1.0", "1.0"
    })
    public void testZero(final double x) {
        assertEquals(Double.valueOf(0.0), alg.zero(Double.valueOf(x)));
    }

    @ParameterizedTest(name = "Test {0} = Double[{0}]")
    @CsvSource({
        "0.0", "-1.0", "1.0"
    })
    public void testAsDouble(final double x) {
        assertEquals(Double.valueOf(x), alg.asDouble(Double.valueOf(x)));
    }

    @ParameterizedTest(name = "Test abs[{0}] = {1}")
    @CsvSource({
        "0.0, 0.0",
        "-1.0, 1.0",
        "1.0, 1.0"
    })
    public void testAbs(final double x, final double abs) {
        assertEquals(abs, alg.abs(Double.valueOf(x)));
    }

    @ParameterizedTest(name = "Test exp[{0}] = {1}")
    @CsvSource({
        "0.0, 1.0",
        "-1.0, 0.367879",
        "1.0, 2.718281"
    })
    public void testExp(final double x, final double exp) {
        assertEquals(exp, alg.exp(Double.valueOf(x)), 0.000001);
    }

    @ParameterizedTest(name = "Test log[{0}] = {1}")
    @CsvSource({
        "1.0, 0.0",
        "1.5, 0.405465"
    })
    public void testLog(final double x, final double log) {
        assertEquals(log, alg.log(Double.valueOf(x)), 0.000001);
    }

    @ParameterizedTest(name = "Test log10[{0}] = {1}")
    @CsvSource({
        "1.0, 0.0",
        "1.5, 0.176091"
    })
    public void testLog10(final double x, final double log10) {
        assertEquals(log10, alg.log10(Double.valueOf(x)), 0.000001);
    }

    @ParameterizedTest(name = "Test rint[{0}] = {1}")
    @CsvSource({
        "0.0, 0.0",
        "1.5, 2.0",
        "2.1, 2.0"
    })
    public void testRint(final double x, final double rint) {
        assertEquals(rint, alg.rint(Double.valueOf(x)), 0.000001);
    }

    @ParameterizedTest(name = "Test sqrt[{0}] = {1}")
    @CsvSource({
        "0.0, 0.0",
        "9.0, 3.0",
        "5.0, 2.236067"
    })
    public void testSqrt(final double x, final double sqrt) {
        assertEquals(sqrt, alg.sqrt(Double.valueOf(x)), 0.000001);
    }

    @ParameterizedTest(name = "Test cbrt[{0}] = {1}")
    @CsvSource({
        "0.0, 0.0",
        "8.0, 2.0",
        "5.0, 1.709975"
    })
    public void testCbrt(final double x, final double cbrt) {
        assertEquals(cbrt, alg.cbrt(Double.valueOf(x)), 0.000001);
    }

    @Test
    public void testNumericClass() {
        assertEquals(Double.class, alg.numericClass());
    }
}
