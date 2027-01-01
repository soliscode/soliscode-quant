/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;

import com.soliscode.quant.model.IndexPath;

/// The value that a unit of account has on the day itself, as published ([IndexPath#getAtDate]): Mexico's UDI, for one.
/// A bond whose amounts are in the unit has the base `new IndexBase.Level(1)`, so that its ratio is the unit's value.
/// Where a payment is converted on the day it is made, the indexation has [IndexDate#PAYMENT].
public record UnitOfAccount() implements IndexReference {

    @Override
    public double level(final IndexPath index, final LocalDate date, final IndexRounding rounding) {
        return rounding.level().round(IndexLevels.level(index.getAtDate(date), date)).doubleValue();
    }
}
