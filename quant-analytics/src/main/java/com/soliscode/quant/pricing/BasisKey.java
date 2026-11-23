/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Objects;

import com.soliscode.quant.rate.InterestRateBasis;

/// A yield basis as a key of what is compiled or solved on it (F-001 requirements R-36, R-40; design section 19.7).
/// `InterestRateBasis.equals` compares the fields a basis was built with, while the compiled walk reads its
/// overridable accessors (`getDayCount()`), and a caller's subclass can answer them as it likes: so the library's own
/// bases, of the class `InterestRateBasis` itself with a final-period basis of that class or none, are keyed by
/// value, and any other by identity, which misses the cache where two equal ones are built apart but never gives a
/// wrong value (Codex's code reviews).
///
/// @param value the basis, or its identity for a caller's subclass.
record BasisKey(Object value) {

    /// Makes the key.
    ///
    /// @param value the basis, or its identity.
    BasisKey {
        Objects.requireNonNull(value, "value");
    }

    /// The key of a basis.
    static BasisKey of(final InterestRateBasis basis) {
        final boolean library = basis.getClass() == InterestRateBasis.class
                && basis.getFinalPeriodBasis().map(b -> b.getClass() == InterestRateBasis.class).orElse(true);
        return new BasisKey(library ? basis : new IdentityKey(basis));
    }
}
