/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/// The types of bond and of swap that the library knows, with the conventions each is issued and traded on and the
/// sources of those conventions (F-002 design section 11). [com.soliscode.quant.terms.catalog.BondTypes] and
/// [com.soliscode.quant.terms.catalog.SwapTypes] hold them, and a caller may make a
/// [com.soliscode.quant.terms.catalog.BondType] or a [com.soliscode.quant.terms.catalog.SwapType] of their own.
@NullMarked
package com.soliscode.quant.terms.catalog;

import org.jspecify.annotations.NullMarked;
