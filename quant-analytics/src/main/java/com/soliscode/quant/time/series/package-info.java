/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/// Immutable time series keyed by date: [DoubleDateSeries], with primitive `double` values, and [DateSeries], with
/// values of any type. Each holds its dates as sorted epoch days and is copied when it is built, so a lookup is a
/// binary search over a primitive array that allocates nothing.
@NullMarked
package com.soliscode.quant.time.series;

import org.jspecify.annotations.NullMarked;
