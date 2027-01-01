/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/// The terms of an instrument and the generator that turns them into cash flows (F-002 design sections 2 and 3).
///
/// A [com.soliscode.quant.terms.Leg] is one side's payments: its dates, currency and notional, its coupons in
/// segments, its principal and its indexation. [com.soliscode.quant.terms.BondTerms] holds one leg, its options and
/// how the bond is quoted, and [com.soliscode.quant.terms.SwapTerms] the legs of a swap. Every part is an
/// immutable record, compared by value, which refuses terms that do not go together with an exception naming the part.
/// [com.soliscode.quant.terms.CashflowGenerator] makes the cash flows of any leg.
///
/// The parts that hold a formula are interfaces that a caller may implement:
/// [com.soliscode.quant.terms.CouponTerms], [com.soliscode.quant.terms.PrincipalTerms],
/// [com.soliscode.quant.terms.IndexReference] and [com.soliscode.quant.terms.Quotation].
@NullMarked
package com.soliscode.quant.terms;

import org.jspecify.annotations.NullMarked;
