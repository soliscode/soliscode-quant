/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import java.util.List;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for DerivativeStructureCollectors")
public class DerivativeStructureCollectorsTest {

private static final DerivativeStructureAlgebra ALGEBRA = new DerivativeStructureAlgebra();

    private static final DerivativeStructure ZERO = new DSFactory(1, 2).constant(0.0);

    @Nested
    class SumTest {
        @Test
        public void testSumForEmptyStream() {
            DerivativeStructure sum = List.<DerivativeStructure>of().stream().collect(ALGEBRA.sum(ZERO));
            assertThat(sum.getValue()).isEqualTo(0.0);
        }

        @Test
        public void testSumForSingletonStream() {
            DerivativeStructure sum = List.of(5.0).stream()
                .map(d -> ZERO.getFactory().constant(d))
                .collect(ALGEBRA.sum(ZERO));
            assertThat(sum.getValue()).isEqualTo(5.0);
        }

        @Test
        public void testSumForStream() {
            DerivativeStructure sum = List.of(2.0, 3.0, 4.0).stream()
                .map(d -> ZERO.getFactory().constant(d))
                .collect(ALGEBRA.sum(ZERO));
            assertThat(sum.getValue()).isEqualTo(9.0);
        }

        @Test
        public void testSumForParallelStream() {
            List<Double> list = List.of(1.0, 2.0, 3.0, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0);
            DerivativeStructure sum = list.parallelStream()
                .map(d -> ZERO.getFactory().constant(d))
                .collect(ALGEBRA.sum(ZERO));
            assertThat(sum.getValue()).isEqualTo(55.0);
        }
    }
}
