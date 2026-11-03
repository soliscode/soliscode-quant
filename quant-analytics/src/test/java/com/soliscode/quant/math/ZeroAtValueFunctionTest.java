package com.soliscode.quant.math;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for ZeroAtValueFunction")
public class ZeroAtValueFunctionTest {

    private UnivariateDifferentiableFunction simpleFunction = new UnivariateDifferentiableFunction() {

        @Override
        public double value(final double x) {
            return x - 5.0;
        }

        @Override
        public DerivativeStructure value(final DerivativeStructure x) throws DimensionMismatchException {
            return x.subtract(5.0);
        }
    };

    @Test
    public void testValueOfDouble() {
        UnivariateDifferentiableFunction function = new ZeroAtValueFunction(3.0, simpleFunction);
        assertEquals(-1.0, function.value(7.0));
        assertEquals(0.0, function.value(8.0));
        assertEquals(1.0, function.value(9.0));
    }

    @Test
    public void testValueOfDerivativeStructure() {
        UnivariateDifferentiableFunction function = new ZeroAtValueFunction(3.0, simpleFunction);

        assertEquals(-1.0, function.value(new DerivativeStructure(1, 2, 0, 7.0)).getValue());
        assertEquals(0.0, function.value(new DerivativeStructure(1, 2, 0, 8.0)).getValue());
        assertEquals(1.0, function.value(new DerivativeStructure(1, 2, 0, 9.0)).getValue());
    }

    @Test
    public void testThrowsOnNullFunction() {
        assertThrows(NullPointerException.class, () -> {
            new ZeroAtValueFunction(0.0, null);
        });
    }
}
