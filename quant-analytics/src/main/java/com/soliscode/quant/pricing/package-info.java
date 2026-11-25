/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/**
 * The pricing engine (F-001): the instruments it prices ({@link com.soliscode.quant.pricing.Priceable} and their
 * {@link com.soliscode.quant.pricing.PricingTerms}, {@link com.soliscode.quant.pricing.CashflowInstrument}), its
 * context, its models ({@link com.soliscode.quant.pricing.ValuationModel},
 * {@link com.soliscode.quant.pricing.DiscountingModel}, {@link com.soliscode.quant.pricing.LatticeModel}), its
 * measures and results ({@link com.soliscode.quant.pricing.Measures}, {@link com.soliscode.quant.pricing.Analysis}),
 * the bumps of its effective measures, key-rate DV01s and vega ({@link com.soliscode.quant.pricing.Bumps}), its
 * cache, and its entry points, {@link com.soliscode.quant.pricing.PricingEngine#analyze} and the primitive path,
 * {@link com.soliscode.quant.pricing.PreparedInstrument}. The engine's internals are package-private here (the user's
 * decision on #71). Built (#70, #71, #72, #73).
 */
@NullMarked
package com.soliscode.quant.pricing;

import org.jspecify.annotations.NullMarked;
