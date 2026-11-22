/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/// The named holiday calendars: [Calendars], a constant for each calendar of the regions' packages and for the
/// calendars of no region (`WEEKENDS_ONLY`, `NONE`, `DEFAULT`), and `Calendars.join`. It depends on every region's
/// package, and no calendar package depends on it, so that the calendar packages have no cycle among them.
@NullMarked
package com.soliscode.quant.time.calendar.catalog;

import org.jspecify.annotations.NullMarked;
