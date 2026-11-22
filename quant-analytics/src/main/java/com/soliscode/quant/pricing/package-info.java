/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/**
 * The pricing engine (F-001): the instruments it prices ({@link com.soliscode.quant.pricing.Priceable} and their
 * {@link com.soliscode.quant.pricing.PricingTerms}), its context and its entry points. Built so far (#70): the terms,
 * a first cut of the context and the engine, and the primitive path,
 * {@link com.soliscode.quant.pricing.PreparedInstrument}.
 */
@NullMarked
package com.soliscode.quant.pricing;

import org.jspecify.annotations.NullMarked;
