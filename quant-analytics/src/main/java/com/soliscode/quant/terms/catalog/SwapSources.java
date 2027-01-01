/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.net.URI;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

/// Where the conventions of the types in [SwapTypes] come from, and why those with no source are used.
final class SwapSources {

    /// Why the US dollar and euro types have the accrual dates and the roll that they have.
    static final String LIKE_THE_OTHERS = "The contract templates read for sterling, yen and Swiss franc swaps take "
            + "interest to the adjusted end of a period, and roll on the maturity's day of the month. None was found "
            + "for this type, which takes the same by the user's decision (2027-01-01, #99).";

    static final Source SOFR_TERMS = new Source("PS25/2, table 1, the SOFR overnight index swap",
            "Financial Conduct Authority", uri("https://www.fca.org.uk/publication/policy/ps25-2.pdf"),
            LocalDate.of(2026, 12, 28), Set.of(TermsSetting.COUPON_DAY_COUNT, TermsSetting.COUPON_FREQUENCY,
                    TermsSetting.SETTLEMENT_LAG));

    static final Source SOFR_PAYMENT = new Source("SOFR conventions, comparison chart",
            "Alternative Reference Rates Committee", uri("https://www.newyorkfed.org/medialibrary/Microsites/arrc/"
                    + "files/2019/ARRC_FRN_WG_Comparison_Chart.pdf"), LocalDate.of(2026, 12, 28),
            Set.of(TermsSetting.PAYMENT_LAG));

    /// How an overnight index swap compounds its index.
    static final Source COMPOUNDING = new Source(
            "Documenting RFR derivatives using different approaches, 27 April 2021",
            "International Swaps and Derivatives Association", uri("https://www.isda.org/a/nlzTE"),
            LocalDate.of(2026, 12, 28), Set.of(TermsSetting.INDEX_OBSERVATION));

    static final Source ESTR_TERMS = new Source("Product Eligibility EUR, October 2019", "LCH",
            uri("https://www.lseg.com/content/dam/post-trade/en_us/documents/lch/resources/"
                    + "product-eligibility-eur.pdf"), LocalDate.of(2026, 12, 28),
            Set.of(TermsSetting.COUPON_DAY_COUNT, TermsSetting.PAYMENT_LAG));

    static final Source FIXED_LEGS = new Source("ICE Swap Rate", "ICE Benchmark Administration",
            uri("https://status.ice.com/iba/ice-swap-rate"), LocalDate.of(2026, 12, 28),
            Set.of(TermsSetting.COUPON_DAY_COUNT, TermsSetting.COUPON_FREQUENCY));

    static final Source TONA_CLEARING = new Source("Matters Prescribed as Requirements for Eligible IRS Transactions",
            "Japan Securities Clearing Corporation", uri("https://www.jpx.co.jp/jscc/en/rule/cimhll00000001ow-att/"
                    + "03e_MattersPrescribedasRequirementsforEligibleIRSTransactions.pdf"), LocalDate.of(2026, 12, 28),
            Set.of(TermsSetting.COUPON_DAY_COUNT, TermsSetting.PAYMENT_LAG));

    static final Source EURIBOR_TERMS = new Source("Regulation (EU) 2017/2417, annex, table 1", "European Union",
            uri("https://www.legislation.gov.uk/eur/2017/2417/annex"), LocalDate.of(2026, 12, 28),
            Set.of(TermsSetting.COUPON_DAY_COUNT, TermsSetting.COUPON_FREQUENCY, TermsSetting.SETTLEMENT_LAG));

    static final Source EURIBOR_TEMPLATE = new Source("IRP MTF contract template, euro interest-rate swaps",
            "TP ICAP", Optional.empty(), LocalDate.of(2026, 12, 28), Set.of(TermsSetting.DATE_ADJUSTMENT,
                    TermsSetting.PAYMENT_CALENDAR, TermsSetting.PAYMENT_LAG, TermsSetting.INDEX_OBSERVATION));

    private SwapSources() {
    }

    /// The template of a trading venue's overnight index swaps in a currency, which gives every convention.
    static Source template(final String currency) {
        return new Source("IRP MTF contract template, " + currency + " overnight index swaps", "TP ICAP",
                uri("https://tpicap.com/coexpartners/sites/g/files/escbpb136/files/2024-05/IRP%20MET%20TEMPLATE%20"
                        + currency + "%20OIS.pdf"), LocalDate.of(2027, 1, 1),
                Set.of(TermsSetting.COUPON_DAY_COUNT, TermsSetting.COUPON_FREQUENCY, TermsSetting.DATE_ADJUSTMENT,
                        TermsSetting.ROLL_CONVENTION, TermsSetting.PAYMENT_CALENDAR, TermsSetting.SETTLEMENT_LAG,
                        TermsSetting.PAYMENT_LAG, TermsSetting.ACCRUAL_DATES, TermsSetting.INDEX_OBSERVATION));
    }

    private static Optional<URI> uri(final String address) {
        return Optional.of(URI.create(address));
    }
}
