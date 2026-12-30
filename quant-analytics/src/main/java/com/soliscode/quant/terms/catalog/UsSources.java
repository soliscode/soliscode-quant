/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.net.URI;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

/// Where the conventions of the US types in [BondTypes] come from, and why those with no source are used.
final class UsSources {

    /// Why a type of today's markets has a convention that no source was read for.
    static final String KEPT = "The library's US markets have it, and it is kept so that a bond built on one "
            + "of them builds the same from its type (F-002 decision D-1). No source was read for it.";

    static final String STREET_YIELD = "The street convention of Standard Securities Calculation Methods "
            + "(Securities Industry Association, 1993), a book that was not read. Its regular periods are those of "
            + "MSRB Rule G-33(b) (F-006 requirements R-01 to R-09).";

    static final String ZERO_YIELD = "Half-years counted back from the maturity, with simple interest in the "
            + "last, by the user's decision (F-006 requirements R-18 and R-18a).";

    static final Source TREASURY_PAYMENTS = new Source("31 CFR 356.30, payment dates on a holiday",
            "US Department of the Treasury", uri("https://www.law.cornell.edu/cfr/text/31/356.30"),
            LocalDate.of(2026, 12, 28), Set.of(TermsSetting.DATE_ADJUSTMENT, TermsSetting.PAYMENT_CALENDAR));

    static final Source TREASURY_SETTLEMENT = new Source(
            "White Paper on Clearing and Settlement in the Secondary Market for U.S. Treasury Securities, page 7",
            "Treasury Market Practices Group", uri("https://www.newyorkfed.org/medialibrary/Microsites/tmpg/files/"
            + "CS_FinalPaper_071119.pdf"), LocalDate.of(2026, 12, 28), Set.of(TermsSetting.SETTLEMENT_LAG));

    /// How interest is counted, and when it stops: FINRA's rule for securities other than municipal ones.
    static final Source INTEREST = new Source("Rule 11620, Computation of Interest",
            "Financial Industry Regulatory Authority",
            uri("https://www.finra.org/rules-guidance/rulebooks/finra-rules/11620"),
            LocalDate.of(2026, 12, 28),
            Set.of(TermsSetting.COUPON_DAY_COUNT, TermsSetting.ACCRUAL_DAY_COUNT, TermsSetting.SETTLEMENT_LAG));

    static final Source MUNICIPAL_SETTLEMENT = new Source("Rule G-15(b)(ii)(B), settlement dates",
            "Municipal Securities Rulemaking Board",
            uri("https://www.msrb.org/Rules-and-Interpretations/MSRB-Rules/General/Rule-G-15"),
            LocalDate.of(2026, 12, 30), Set.of(TermsSetting.SETTLEMENT_LAG));

    private UsSources() {
    }

    static Source treasuryFormulas(final String sections, final TermsSetting... settings) {
        return new Source("31 CFR Part 356, Appendix B, " + sections, "US Department of the Treasury",
                uri("https://www.ecfr.gov/current/title-31/subtitle-B/chapter-II/subchapter-A/part-356/"
                        + "appendix-Appendix%20B%20to%20Part%20356"), LocalDate.of(2026, 11, 9), Set.of(settings));
    }

    static Source calculations(final TermsSetting... settings) {
        return new Source("Rule G-33, Calculations", "Municipal Securities Rulemaking Board",
                uri("https://www.msrb.org/Rules-and-Interpretations/MSRB-Rules/General/Rule-G-33"),
                LocalDate.of(2026, 11, 9), Set.of(settings));
    }

    private static Optional<URI> uri(final String address) {
        return Optional.of(URI.create(address));
    }
}
