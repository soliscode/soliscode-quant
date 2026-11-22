/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/// A key that is equal to another only when both hold the same object (F-001 design section 14): the instruments,
/// curves and scenarios are immutable, so their identity stands for their value. Two equal objects built apart give
/// two keys, which miss a cache; they never give a wrong value.
final class IdentityKey {

    private final Object referent;

    IdentityKey(final Object referentArg) {
        this.referent = Objects.requireNonNull(referentArg, "referent");
    }

    @Override
    @SuppressWarnings("ReferenceEquality") // comparing by identity is what this method is for
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof IdentityKey other && referent == other.referent;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(referent);
    }

    @Override
    public String toString() {
        return "IdentityKey[" + referent.getClass().getSimpleName() + "@"
                + Integer.toHexString(System.identityHashCode(referent)) + "]";
    }
}
