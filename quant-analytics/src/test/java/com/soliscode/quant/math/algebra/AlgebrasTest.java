/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for Algebras")
public class AlgebrasTest {

    @Test
    public void testOfDouble() {
        Double value = Double.valueOf(0.0);
        assertEquals(DoubleAlgebra.class, Algebras.of(value).getClass());
    }

    @Test
    public void testOfDerivativeStructure() {
        DerivativeStructure value = new DSFactory(1, 2).variable(0, 0.0);
        assertEquals(DerivativeStructureAlgebra.class, Algebras.of(value).getClass());
    }

    @Test
    public void testOfInteger() {
        Integer value = Integer.valueOf(0);
        assertThrows(UnsupportedOperationException.class, () -> {
            Algebras.of(value);
        });
    }
}
