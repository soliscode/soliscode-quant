/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

/// The base interface for the different types of bond analysis.
///
/// @author evanbergstrom
/// @since 1.0
public interface BondAnalysis {

    /// Return the price of the bond at the settlement date.
    /// @return The price of the bond.
    double getPrice();

    /// Return the duration of the bond for the price at the settlement date. The duration is the
    /// first derivative of the present value with respect to the discount rate (i.e. yield or spread).
    /// @return The duration of the bond.
    double getDuration();

    /// Return the convexity of the bond for the price at the settlement date. The convexity is the
    /// second derivative of the present value with respect to the discount rate (i.e. yield or spread).
    /// @return The convexity of the bond.
    double getConvexity();

    /// Returns the settlement date the price, yield, or spread was calculated at.
    /// @return The settlement date.
    LocalDate getSettleDate();

    /// Returns the present value based upon the price, yield or spread.
    /// @return The present value at the settlement date.
    double getPresentValue();

    /// Returns the present value and the first two derivatives based upon the price, yield or spread.
    /// @return The present value and derivatives at the settlement date.
    DerivativeStructure getPresentValueDerivatives();

    /// Returns the accrued interest at the settlement date that is owed to the seller of the bond.
    /// @return The accrued interest at settle.
    double getAccruedInterest();

    /// This will return the rate (yield) or spread at the settlement date depending on the type
    /// of analysis performed.
    /// @return The rate or spread at settle.
    double getRateOrSpread();

    /// Return the clean price as settle. The clean price is the price without accrued interest.
    /// @return The clean price for the bond at settle.
    default double cleanPrice() {
        return getPresentValue() - getAccruedInterest();
    }

    /// Return the dirty price as settle. The dirty price is the price with accrued interest.
    /// @return The dirty price for the bond at settle.
    default double dirtyPrice() {
        return getPresentValue();
    }
}
