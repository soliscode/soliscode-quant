/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

/**
 * The price convention indicates how a bond price is quoted in the market.
 */
public enum PriceConvention {

    /** The clean price (without accrued interest) is used to quote the bond. */
    CLEAN_PRICE {
        @Override
        public double priceFromPresentValue(final double presentValue, final double accruedInterest) {
            return presentValue - accruedInterest;
        }

        @Override
        public double presentValueFromPrice(final double price, final double accruedInterest) {
            return price + accruedInterest;
        }
    },

    /** The dirty price (with accrued interest) is used to quote the bond. */
    DIRTY_PRICE {
        @Override
        public double priceFromPresentValue(final double presentValue, final double accruedInterest) {
            return presentValue;
        }

        @Override
        public double presentValueFromPrice(final double price, final double accruedInterest) {
            return price;
        }
    };

    /**
     * Returns the price of the bond based upon the present value and the accrued interest according to the
     * market convention.
     *
     * @param presentValue      The present value of the bond at settlement.
     * @param accruedInterest   The accrued interest of the bond at settlement.
     * @return The price of the bond based upon the market convention.
     */
    public abstract double priceFromPresentValue(double presentValue, double accruedInterest);

    /**
     * Returns the present value of the bond based upon the price and the accrued interest according to the
     * market convention.
     *
     * @param price             The price of the bond at settlement.
     * @param accruedInterest   The accrued interest of the bond at settlement.
     * @return The present value of the bond based upon the market convention.
     */
    public abstract double presentValueFromPrice(double price, double accruedInterest);
}
