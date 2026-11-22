/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for DoubleCollectors class")
public class DoubleCollectorsTest {

    private static final DoubleAlgebra ALGEBRA = new DoubleAlgebra();

    @Nested
    class SumTest {
        @Test
        public void testSumForEmptyStream() {
            double sum = List.<Double>of().stream().collect(ALGEBRA.sum(0.0));
            assertThat(sum).isEqualTo(0.0);
        }

        @Test
        public void testSumForSingletonStream() {
            double sum = List.of(5.0).stream().collect(ALGEBRA.sum(0.0));
            assertThat(sum).isEqualTo(5.0);
        }

        @Test
        public void testSumForStream() {
            double sum = List.of(2.0, 3.0, 4.0).stream().collect(ALGEBRA.sum(0.0));
            assertThat(sum).isEqualTo(9.0);
        }

        @Test
        public void testSumForParallelStream() {
            List<Double> list = List.of(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0);
            double sum = list.parallelStream().collect(ALGEBRA.sum(0.0));
            assertThat(sum).isEqualTo(55.0);
        }
    }
}
