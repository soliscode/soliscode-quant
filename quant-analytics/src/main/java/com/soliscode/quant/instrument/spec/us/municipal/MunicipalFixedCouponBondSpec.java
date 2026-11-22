/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument.spec.us.municipal;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.FixedCouponBondSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.us.USMunicipalBondMarket;

/**
 * Models a municipal fixed coupon bond. This class has a builder that initializes a fixed coupon bond model with
 * default values that are appropriate for the majority of bonds in the municipal bond market.
 *
 * <table>
 * <caption>Required Fields</caption>
 * <tr><th>Field</th><th>Accessor Method</th></tr>
 * <tr><td>Maturity Date</td> <td>{@code setMaturityDate()}</td></tr>
 * <tr><td>Annual Rate</td>   <td>{@code setAnnualRate()}</td></tr>
 * <tr><td>First Settle Date</td><td>{@code setFirstSettleDate()}</td></tr>
 * </table>
 *
 * <table>
 * <caption>Default Values</caption>
 * <tr><th>Field</th>                 <th>Default Value</th></tr>
 * <tr><td>Market</td>                <td>{@link Markets#US_MUNICIPAL_BOND_MARKET}</td></tr>
 * <tr><td>Original Notional</td>     <td>100.0</td></tr>
 * <tr><td>Settlement Date Offset</td><td>{@value USMunicipalBondMarket#DEFAULT_SETTLE_DATE_OFFSET}</td></tr>
 * </table>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class MunicipalFixedCouponBondSpec extends FixedCouponBondSpec {

    private static final FixedCouponBondSpec INSTANCE = new MunicipalFixedCouponBondSpec();

    /**
     * Creates a new {@code MunicipalFixedCouponBondSpec}.
     */
    public MunicipalFixedCouponBondSpec() {
    }

    /**
     * Returns the shared instance of this specification.
     *
     * @return The shared instance.
     */
    public static FixedCouponBondSpec getInstance() {
        return INSTANCE;
    }

    @Override
    public void setDefaults(final FixedCouponBond.Builder builder) {
        BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;
        setDefaultsFromMarket(builder, market);
    }

    /**
     * Returns a new fixed coupon bond builder that uses the shared instance of this specification.
     *
     * @return A new builder.
     */
    public static FixedCouponBond.Builder builder() {
        return new FixedCouponBond.Builder(getInstance());
    }
}
