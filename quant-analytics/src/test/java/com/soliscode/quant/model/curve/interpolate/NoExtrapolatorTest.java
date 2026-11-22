/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for NoExtrapolator")
public class NoExtrapolatorTest {

    @Test
    @DisplayName("NoExtrapolator always throws exception on interpolation.")
    public void testThrowsOnInterpolate() {
        Extrapolator extrapolator = new NoExtrapolator();
        assertThrows(UnsupportedOperationException.class, () -> {
            extrapolator.extrapolate(1.0);
        });
    }
}
