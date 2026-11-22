/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/**
 * Interfaces and implementations for business date adjustment
 * methodologies. These methodologies are used to adjust a payment that would otherwise
 * occur on a non-business date (i.e. holiday) on to a valid business date.
 * <p>The interface for all the date adjustment methodologies is defined in the
 * {@link com.soliscode.quant.time.calendar.DateAdjustment} class</p>
 * <p>None of the date adjustment classes contain state. They are designed to be used
 * as singleton instances. The instances of each class can be referenced from the
 * {@link com.soliscode.quant.time.adjust.DateAdjustments} class.</p>
 *
 * @since 1.0.0
 * @author evanbergstrom
 * @version 1.0.0
 */
@NullMarked
package com.soliscode.quant.time.adjust;

import org.jspecify.annotations.NullMarked;
