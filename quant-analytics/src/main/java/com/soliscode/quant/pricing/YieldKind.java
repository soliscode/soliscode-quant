/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

/// Which yield a yield measure is on (F-001 requirements R-15, R-17): the yield to the redemption that the option
/// convention chooses, or the yield to worst.
public enum YieldKind {

    /// The yield with the options exercised by the context's option convention: a yield to maturity, to call or to
    /// put as the convention says (R-14).
    CONVENTION,

    /// The yield to worst: the lowest yield over the redemptions the options allow, whatever the convention (R-15;
    /// SSCM, and MSRB Rule G-15(a) for municipals).
    TO_WORST
}
