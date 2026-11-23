/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

/// A model's average and maximum life at a spread (F-001 requirements R-24, design section 6), as
/// [ModelValuation#lives] gives them, each in years.
public final class ModelLives {

    private final double averageLife;
    private final double maximumLife;

    /// Makes the lives.
    ///
    /// @param averageLifeArg the average life, in years.
    /// @param maximumLifeArg the maximum life, in years.
    public ModelLives(final double averageLifeArg, final double maximumLifeArg) {
        this.averageLife = averageLifeArg;
        this.maximumLife = maximumLifeArg;
    }

    /// Returns the average life.
    ///
    /// @return the average life, in years.
    public double getAverageLife() {
        return averageLife;
    }

    /// Returns the maximum life.
    ///
    /// @return the maximum life, in years.
    public double getMaximumLife() {
        return maximumLife;
    }
}
