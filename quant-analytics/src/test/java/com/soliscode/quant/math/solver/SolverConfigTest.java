package com.soliscode.quant.math.solver;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for SolverConfig")
public class SolverConfigTest {

    @Test
    @DisplayName("Test constructor with accuracy value")
    public void testAccuracyConstructor() {
        SolverConfig config = new SolverConfig(5.0);

        assertEquals(5.0, config.getAccuracy());
        assertEquals(Integer.MAX_VALUE, config.getMaxEvals());
        assertEquals(Double.MIN_VALUE, config.getMinValue());
        assertEquals(Double.MAX_VALUE, config.getMaxValue());
    }

    @Test
    @DisplayName("Test constructor with accuracy and max evals value")
    public void testAccuracyAndMaxEvalConstructor() {
        SolverConfig config = new SolverConfig(5.0, 100);

        assertEquals(5.0, config.getAccuracy());
        assertEquals(100, config.getMaxEvals());
        assertEquals(Double.MIN_VALUE, config.getMinValue());
        assertEquals(Double.MAX_VALUE, config.getMaxValue());
    }

    @Test
    @DisplayName("Test fields constructor")
    public void testFieldsConstructor() {
        SolverConfig config = new SolverConfig(5.0, 100, 0.5, 6.0);

        assertEquals(5.0, config.getAccuracy());
        assertEquals(100, config.getMaxEvals());
        assertEquals(0.5, config.getMinValue());
        assertEquals(6.0, config.getMaxValue());
    }

    @Test
    @DisplayName("Test fields constructor throws on negative max evals")
    public void testFieldsConstructorThrowsOnNegativeEvals() {
        assertThrows(IllegalArgumentException.class, () -> {
            new SolverConfig(5.0, -100, 0.5, 6.0);
        });
    }
}
