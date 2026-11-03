package com.soliscode.quant.math.algebra;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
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
        DerivativeStructure value = new DerivativeStructure(1, 2, 0, 0.0);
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
