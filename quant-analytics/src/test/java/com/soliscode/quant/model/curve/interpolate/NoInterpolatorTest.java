/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for NoInterpolator")
public class NoInterpolatorTest {

    @Test
    @DisplayName("NoInterpolator always throws exception on interpolation.")
    public void testThrowsOnInterpolate() {
        Interpolator interpolator = new NoInterpolator();
        assertThrows(UnsupportedOperationException.class, () -> {
            interpolator.interpolate(1, 3, 2);
        });
    }
}
