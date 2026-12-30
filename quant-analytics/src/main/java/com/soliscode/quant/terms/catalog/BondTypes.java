/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.terms.BondSettings;
import com.soliscode.quant.terms.CouponTiming;

/// The library's types of bond (F-002 requirements R-40 to R-45). Each names its sources, the conventions it uses with
/// none, and those that the caller must set.
public final class BondTypes {

    /// US Treasury notes and bonds. Interest is counted by actual days in the coupon period, twice a year (31 CFR Part
    /// 356, Appendix B). A payment due on a day the Federal Reserve is closed is made on the next it is open, without
    /// more interest (31 CFR 356.30). A trade settles on the next business day (Treasury Market Practices Group,
    /// *White Paper on Clearing and Settlement in the Secondary Market for U.S. Treasury Securities*, page 7).
    public static final BondType US_TREASURY = BondType.builder("US.TREASURY", Markets.US_TREASURY_BOND_MARKET)
            .setName("US Treasury note or bond")
            .addSource(UsSources.treasuryFormulas("sections I and II", TermsSetting.COUPON_DAY_COUNT,
                    TermsSetting.ACCRUAL_DAY_COUNT, TermsSetting.COUPON_FREQUENCY))
            .addSource(UsSources.TREASURY_PAYMENTS)
            .addSource(UsSources.TREASURY_SETTLEMENT)
            .addAssumed(UsSources.STREET_YIELD, TermsSetting.YIELD_BASIS)
            .addAssumed(UsSources.KEPT, TermsSetting.REDEMPTION_ADJUSTMENT, TermsSetting.ROLL_CONVENTION,
                    TermsSetting.EX_COUPON, TermsSetting.QUOTATION)
            .build();

    /// US agency bonds. Interest is counted on 30/360 (FINRA Rule 11620(b)), and stops on the business day after the
    /// trade (FINRA Rule 11620(a)), when it settles.
    public static final BondType US_AGENCY = street("US.AGENCY", "US agency bond", Markets.US_AGENCY_BOND_MARKET);

    /// US corporate bonds. Interest is counted on 30/360 (FINRA Rule 11620(b)), and stops on the business day after the
    /// trade (FINRA Rule 11620(a)), when it settles.
    public static final BondType US_CORPORATE = street("US.CORPORATE", "US corporate bond",
            Markets.US_CORPORATE_BOND_MARKET);

    /// US municipal bonds, by MSRB Rule G-33: interest on 30/360 (section (e)), accrued by the days over 360 (section
    /// (a)), and the yield of section (b)(i)(B). A trade settles on the next business day (MSRB Rule G-15(b)(ii)(B)).
    public static final BondType US_MUNICIPAL = municipal("US.MUNICIPAL", "US municipal bond", CouponTiming.PERIODIC)
            .addSource(UsSources.calculations(TermsSetting.COUPON_DAY_COUNT, TermsSetting.ACCRUAL_DAY_COUNT,
                    TermsSetting.YIELD_BASIS))
            .addAssumed(UsSources.KEPT, TermsSetting.COUPON_FREQUENCY, TermsSetting.ROLL_CONVENTION,
                    TermsSetting.EX_COUPON)
            .build();

    /// US municipal notes, which pay their interest at maturity, by MSRB Rule G-33: interest on 30/360 (section (e))
    /// and the yield of section (b)(i)(A). A note's offering yield is its rate where it is not set.
    public static final BondType US_MUNICIPAL_NOTE = municipal("US.MUNICIPAL_NOTE", "US municipal note",
            CouponTiming.AT_MATURITY)
            .addDefaults(BondTypes::yieldFromInterest)
            .addSource(UsSources.calculations(TermsSetting.COUPON_DAY_COUNT, TermsSetting.YIELD_BASIS))
            .build();

    /// US municipal bonds with no coupon. Their yield presumes semiannual compounding (the MSRB's notice of 1982), on
    /// half-years counted back from the maturity.
    public static final BondType US_MUNICIPAL_ZERO = municipal("US.MUNICIPAL_ZERO", "US municipal zero-coupon bond",
            CouponTiming.NONE)
            .addAssumed(UsSources.ZERO_YIELD, TermsSetting.YIELD_BASIS)
            .addAssumed(UsSources.KEPT, TermsSetting.ROLL_CONVENTION)
            .build();

    /// US Treasury bills, quoted on the investment rate of 31 CFR Part 356, Appendix B, section VI. They pay on the
    /// days that Treasury notes do, and settle as they do.
    public static final BondType US_BILL = BondType.builder("US.BILL", Markets.US_TREASURY_BOND_MARKET)
            .setName("US Treasury bill").setCouponTiming(CouponTiming.NONE)
            .addSource(UsSources.treasuryFormulas("section VI", TermsSetting.YIELD_BASIS))
            .addSource(UsSources.TREASURY_PAYMENTS)
            .addSource(UsSources.TREASURY_SETTLEMENT)
            .addAssumed(UsSources.KEPT, TermsSetting.REDEMPTION_ADJUSTMENT, TermsSetting.ROLL_CONVENTION,
                    TermsSetting.QUOTATION)
            .build();

    /// US Treasury STRIPS: the coupons and the principal of notes and bonds, traded apart. They pay on the days that
    /// Treasury notes do. No source was read for how they are quoted or settled.
    public static final BondType US_STRIPS = BondType.builder("US.STRIPS", Markets.US_TREASURY_BOND_MARKET)
            .setName("US Treasury STRIPS").setCouponTiming(CouponTiming.NONE)
            .addSource(UsSources.TREASURY_PAYMENTS)
            .addAssumed(UsSources.ZERO_YIELD, TermsSetting.YIELD_BASIS)
            .addAssumed(UsSources.KEPT, TermsSetting.REDEMPTION_ADJUSTMENT, TermsSetting.ROLL_CONVENTION,
                    TermsSetting.QUOTATION, TermsSetting.SETTLEMENT_LAG)
            .build();

    /// Every type here.
    public static final List<BondType> VALUES = List.of(US_TREASURY, US_AGENCY, US_CORPORATE, US_MUNICIPAL,
            US_MUNICIPAL_NOTE, US_MUNICIPAL_ZERO, US_BILL, US_STRIPS);

    private BondTypes() {
    }

    /// Returns the type with an identifier.
    ///
    /// @param id the identifier, such as `US.TREASURY`.
    /// @return the type, or empty if the library has none of that identifier.
    /// @throws NullPointerException if `id` is `null`.
    public static Optional<BondType> find(final String id) {
        Objects.requireNonNull(id, "id");
        return VALUES.stream().filter(type -> type.getId().equals(id)).findFirst();
    }

    private static void yieldFromInterest(final BondSettings<?> settings) {
        settings.setOfferingYieldFromInterest(true);
    }

    private static BondType street(final String id, final String name, final BondMarket market) {
        return BondType.builder(id, market).setName(name)
                .addSource(UsSources.INTEREST)
                .addAssumed(UsSources.STREET_YIELD, TermsSetting.YIELD_BASIS)
                .addAssumed(UsSources.KEPT, TermsSetting.COUPON_FREQUENCY, TermsSetting.DATE_ADJUSTMENT,
                        TermsSetting.REDEMPTION_ADJUSTMENT, TermsSetting.ROLL_CONVENTION, TermsSetting.PAYMENT_CALENDAR,
                        TermsSetting.EX_COUPON, TermsSetting.QUOTATION)
                .build();
    }

    private static BondType.Builder municipal(final String id, final String name, final CouponTiming timing) {
        return BondType.builder(id, Markets.US_MUNICIPAL_BOND_MARKET).setName(name).setCouponTiming(timing)
                .addSource(UsSources.MUNICIPAL_SETTLEMENT)
                .addAssumed(UsSources.KEPT, TermsSetting.DATE_ADJUSTMENT, TermsSetting.REDEMPTION_ADJUSTMENT,
                        TermsSetting.PAYMENT_CALENDAR, TermsSetting.QUOTATION);
    }
}
