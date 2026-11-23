/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/**
 * The pricing engine (F-001): the instruments it prices ({@link com.soliscode.quant.pricing.Priceable} and their
 * {@link com.soliscode.quant.pricing.PricingTerms}, {@link com.soliscode.quant.pricing.CashflowInstrument}), its
 * context, its models ({@link com.soliscode.quant.pricing.ValuationModel},
 * {@link com.soliscode.quant.pricing.DiscountingModel}), its measures and results
 * ({@link com.soliscode.quant.pricing.Measures}, {@link com.soliscode.quant.pricing.Analysis}), its cache, and its
 * entry points, {@link com.soliscode.quant.pricing.PricingEngine#analyze} and the primitive path,
 * {@link com.soliscode.quant.pricing.PreparedInstrument}. The engine's internals are package-private here (the user's
 * decision on #71). Built (#70, #71); the lattice model is #72's and the bump measures #73's.
 */
@NullMarked
package com.soliscode.quant.pricing;

import org.jspecify.annotations.NullMarked;
