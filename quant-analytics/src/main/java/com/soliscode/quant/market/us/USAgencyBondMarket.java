/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.us;

/// The market for U.S. agency bonds (F-006): the defaults of [USCorporateBondMarket], since agencies follow the same
/// street convention (*Standard Securities Calculation Methods*) and 30/360 (FINRA Rule 11620(b)); its market
/// convention is [USCorporateBondMarket#MARKET_CONVENTION].
public class USAgencyBondMarket extends USCorporateBondMarket {

    private static final String NAME = "U.S. Agency Bond Market";

    /// The U.S. agency bond market.
    public USAgencyBondMarket() {
        super(NAME);
    }
}
