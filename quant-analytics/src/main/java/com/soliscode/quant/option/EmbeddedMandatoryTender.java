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
package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.option.style.OptionStyle;

/// A mandatory tender (F-006 design section 3.5, requirements R-19): the holder must tender the whole bond on a set
/// date for a set price, so the redemption is certain. MSRB Rule G-15(a)(i)(A)(5)(c)(iv)(C):
///
/// > (C) Mandatory tender dates. For those securities subject to a mandatory tender date, the mandatory tender date
/// > and dollar price of redemption shall be used in computations in lieu of nominal maturity date and maturity
/// > value.
///
/// It is a certain redemption ([EmbeddedOption#isCertain]): a full call exercised on its one date under every option
/// convention, `OptionConventions.ALL_NEVER` included. A call the issuer has not defeased can still be exercised
/// before it (F-006 requirements D-5). Its date is set, so it takes no days of notice after trade. It equals only
/// another mandatory tender.
public final class EmbeddedMandatoryTender extends EmbeddedFullCallOption {

    /// A mandatory tender on a date at a price.
    ///
    /// @param redemptionDate the mandatory tender date, on which the bond is redeemed
    /// @param price          the dollar price of redemption, for the bond's original notional (as a call's price is)
    /// @throws NullPointerException if `redemptionDate` is null
    public EmbeddedMandatoryTender(final LocalDate redemptionDate, final double price) {
        super(price, new EuropeanOptionStyle(Objects.requireNonNull(redemptionDate, "redemptionDate"), 0), false);
    }

    /// The mandatory tender date, on which the bond is redeemed.
    ///
    /// @return the redemption date
    public LocalDate getRedemptionDate() {
        return getExerciseStyle().getExpirationDate();
    }

    @Override
    public int hashCode() {
        return super.hashCode();
    }

    @Override
    public boolean equals(final Object obj) {
        return super.equals(obj) && obj instanceof EmbeddedMandatoryTender;
    }

    @Override
    public String toString() {
        return EmbeddedMandatoryTender.class.getSimpleName() + " [price=" + getPrice() + ", redemptionDate="
                + getRedemptionDate() + "]";
    }

    /// Always: the redemption is certain.
    ///
    /// @return `true`
    @Override
    public boolean isCertain() {
        return true;
    }

    /// This mandatory tender itself: its date is set, so no notice is to be given.
    ///
    /// @param noticeAfterTradeDays the days of notice after trade, which do not apply
    /// @return this mandatory tender
    /// @throws IllegalArgumentException if `noticeAfterTradeDays` is negative
    @Override
    public EmbeddedMandatoryTender withNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        if (noticeAfterTradeDays < 0) {
            throw new IllegalArgumentException("noticeAfterTradeDays must not be negative: " + noticeAfterTradeDays);
        }
        return this;
    }

    /// This mandatory tender itself: its date is set, so the market's notice does not apply (F-006 design 10.5).
    ///
    /// @param noticeAfterTradeDays the market's days of notice after trade, which do not apply
    /// @return this mandatory tender
    /// @throws IllegalArgumentException if `noticeAfterTradeDays` is negative
    @Override
    public EmbeddedMandatoryTender withMarketNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        return withNoticeAfterTradeDays(noticeAfterTradeDays);
    }

    /// This mandatory tender itself: its date and style are set when it is made.
    ///
    /// @param exerciseStyleArg the exercise style, which does not apply
    /// @return this mandatory tender
    @Override
    protected EmbeddedMandatoryTender withExerciseStyle(final OptionStyle exerciseStyleArg) {
        return this;
    }

    /// Always: the redemption is certain.
    ///
    /// @return `true`
    @Override
    public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        return true;
    }
}
