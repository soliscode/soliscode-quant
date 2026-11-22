/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

/**
 * Utility class containing standard option conventions.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class OptionConventions {

    // ----------------------------------------------------------------------
    // Common Conventions
    // ----------------------------------------------------------------------

    /**
     * Selects the {@link ExerciseStrategy#NEVER} for all option types. This is cause all
     * embedded options to be ignored.
     */
    public static final OptionConvention ALL_NEVER = new OptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .build();

    /**
     * Selects the {@link ExerciseStrategy#OPTIMAL} for all option types. This will cause
     * all options to be exercised when they are in-the-money.
     */
    public static final OptionConvention ALL_OPTIMAL = new OptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.OPTIMAL)
            .build();

    /**
     * Selects the {@link ExerciseStrategy#ALWAYS} for all option types. This will cause
     * all options to be exercised as soon as they are available.
     */
    public static final OptionConvention ALL_ALWAYS = new OptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.ALWAYS)
            .build();

    /**
     * Only considers call options and always exercises the first call option as soon as it is active.
     */
    public static final OptionConvention FIRST_CALL = new OptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .setFullCallStrategy(ExerciseStrategy.ALWAYS)
            .build();

    /**
     * Only considers put options and always exercises the first put option as soon as it is active.
     */
    public static final OptionConvention FIRST_PUT = new OptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .setPutStrategy(ExerciseStrategy.ALWAYS)
            .build();

    /**
     * Only considers call options and only exercises them when they are in the money. This is the
     * strategy used for most Yield-To-Worst calculations.
     */
    public static final OptionConvention ONLY_OPTIMAL_CALLS = new OptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .setFullCallStrategy(ExerciseStrategy.OPTIMAL)
            .build();

    /**
     * The option convention to use when one has not been specified.
     */
    public static final OptionConvention DEFAULT = OptionConventions.ALL_OPTIMAL;

    // ----------------------------------------------------------------------
    // Market Specific Conventions
    // ----------------------------------------------------------------------

    /**
     * Standard option assumptions for the U.S. treasury market. This is the option convention used
     * by {@link com.soliscode.quant.market.catalog.Markets#US_TREASURY_BOND_MARKET Markets.US_TREASURY_BOND_MARKET}. It
     * does not consider any options.
     */
    public static final OptionConvention US_TREASURY = ALL_NEVER;

    /**
     * Standard option assumptions for the U.S. municipal market. This is the option convention used
     * by {@link com.soliscode.quant.market.catalog.Markets#US_MUNICIPAL_BOND_MARKET Markets.US_MUNICIPAL_BOND_MARKET}.
     * It only considers call options, and assumes optimal
     * call exercise (i.e. Yield-To-Worst).
     */
    public static final OptionConvention US_MUNICIPAL = ONLY_OPTIMAL_CALLS;

    // Do not allow instantiation of this utility class.
    private OptionConventions() {
    }
}
