/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/// The named markets: [Markets], a constant for the default market, the default bond market and each US bond market,
/// and [SwapMarkets], one for the swaps of each currency.
/// It depends on `market` and `market.us`, and neither depends on it, so that the market packages have no cycle
/// among them.
@NullMarked
package com.soliscode.quant.market.catalog;

import org.jspecify.annotations.NullMarked;
