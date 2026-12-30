/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;

/// The builders' check that a setting was given.
final class Required {

    private Required() {
    }

    /// Returns a setting, refused if it was not given.
    static <T> T setting(final @Nullable T value, final String name) {
        if (value == null) {
            throw new IncompleteBuilderException(name + " is required");
        }
        return value;
    }
}
