/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.catalog;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.DefaultBondMarket;
import com.soliscode.quant.market.DefaultMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.us.USAgencyBondMarket;
import com.soliscode.quant.market.us.USCorporateBondMarket;
import com.soliscode.quant.market.us.USMunicipalBondMarket;
import com.soliscode.quant.market.us.USTreasuryBondMarket;

/**
 * This class contains all the market instances that define the conventions and defaults for financial markets.
 * <p>
 * Instances of the {@code Market} interface can be used to set all the default values for a market into a instrument
 * builder. The individual settings can then be overridden as needed.
 * <p>
 * For example, to create a treasury bond:</p>
 * ```java
 *     FixedCouponBond bond = new FixedCouponBond.Builder()
 *             .setMarket(Markets.US_TREASURY_BOND_MARKET)
 *             //...
 *             .build();
 * ```
 * <p>
 * Or, to create a U.S. municipal bond:</p>
 * ```java
 *     FixedCouponBond bond = new FixedCouponBond.Builder()
 *             .setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
 *             //...
 *             .build();
 * ```
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see Market
 * @see BondMarket
 */
public final class Markets {

    /** The default market used by instruments that have not had the market set. */
    public static final DefaultMarket DEFAULT_MARKET = new DefaultMarket();

    /** The default bond market used by bonds that have not had the market set. */
    public static final DefaultBondMarket DEFAULT_BOND_MARKET = new DefaultBondMarket();

    /** The U.S. Municipal Bond Market. */
    public static final USMunicipalBondMarket US_MUNICIPAL_BOND_MARKET = new USMunicipalBondMarket();

    /** The U.S. Treasury Bond Market */
    public static final USTreasuryBondMarket US_TREASURY_BOND_MARKET = new USTreasuryBondMarket();

    /** The U.S. Corporate Bond Market (F-006). */
    public static final USCorporateBondMarket US_CORPORATE_BOND_MARKET = new USCorporateBondMarket();

    /** The U.S. Agency Bond Market (F-006). */
    public static final USAgencyBondMarket US_AGENCY_BOND_MARKET = new USAgencyBondMarket();

    private Markets() {
    }

    /**
     * Gets an instance of the default market.
     * @return an instance of market.
     */
    public static Market defaultMarket() {
        return DEFAULT_MARKET;
    }

    /**
     * Gets an instance of the default bond market.
     * @return an instance of bond market.
     */
    public static BondMarket defaultBondMarket() {
        return DEFAULT_BOND_MARKET;
    }
}
