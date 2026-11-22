/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

/**
 * The exercise policy controls if options are exercised. Normally, options are exercised when they are
 * <a href="../doc-files/glossary.html#in_the_money">in-the-money</a>.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public enum ExercisePolicy {

    /** Do not exercise the option, even if it is in-the-money. */
    NEVER,

    /** Exercise the option when it is in-the-money. */
    OPTIMAL,

    /** Always exercise the option, even if it is out-of-the-money. */
    ALWAYS
}
