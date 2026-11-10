/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
