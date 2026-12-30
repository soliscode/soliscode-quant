/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// What a leg pays for a first period that is shorter than a regular one.
public enum FirstCoupon {

    /// Interest for the days of the period.
    PRORATED,

    /// The whole coupon of the regular period that the first period is the end of. The interest accrues from that
    /// period's start, before the leg's own, so a buyer pays the accrued interest of the days before the issue. It
    /// is so in Brazil (ANBIMA, *Metodologia de Precificação de Títulos Públicos Federais*, November 2023: "a taxa
    /// integral definida para seis meses, independente da data de emissão do título"), in Sweden (Swedish National
    /// Debt Office, terms of SGB 1068: "a full coupon is paid also on the first coupon date") and in Denmark
    /// (Danmarks Nationalbank, terms of DGB 2.00% 2028: "covers an interest period of one year, adjustment being
    /// made on sale for accrued interest").
    FULL
}
