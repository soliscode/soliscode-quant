package com.soliscode.quant.market;

import com.soliscode.quant.option.ExerciseStrategy;

/**
 * Utility class containing standard option conventions.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class OptionConventions {

    // Do not allow instantiation of this utility class. */
    private OptionConventions() {
    }

    // ----------------------------------------------------------------------
    // Common Conventions
    // ----------------------------------------------------------------------

    /**
     * Selects the {@link ExerciseStrategy#NEVER} for all option types. This is cause all
     * embedded options to be ignored.
     */
    public static final OptionConvention ALL_NEVER = new CustomOptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .build();


    /**
     * Selects the {@link ExerciseStrategy#OPTIMAL} for all option types. This will cause
     * all options to be exercised when they are in-the-money.
     */
    public static final OptionConvention ALL_OPTIMAL = new CustomOptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.OPTIMAL)
            .build();

    /**
     * Selects the {@link ExerciseStrategy#ALWAYS} for all option types. This will cause
     * all options to be exercised as soon as they are available.
     */
    public static final OptionConvention ALL_ALWAYS = new CustomOptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.ALWAYS)
            .build();

    /**
     * Only considers call options and always exercises the first call option as soon as it is active.
     */
    public static final OptionConvention FIRST_CALL = new CustomOptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .setFullCallStrategy(ExerciseStrategy.ALWAYS)
            .build();

    /**
     * Only considers put options and always exercises the first put option as soon as it is active.
     */
    public static final OptionConvention FIRST_PUT = new CustomOptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .setPutStrategy(ExerciseStrategy.ALWAYS)
            .build();

    /**
     * Only considers call options and only exercises them when they are in the money. This is the
     * strategy used for most Yield-To-Worst calculations.
     */
    public static final OptionConvention ONLY_OPTIMAL_CALLS = new CustomOptionConvention.Builder()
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
     * by {@link Markets#US_TREASURY_BOND_MARKET}. It does not consider any options.
     */
    public static final OptionConvention US_TREASURY = ALL_NEVER;

    /**
     * Standard option assumptions for the U.S. municipal market. This is the option convention used
     * by {@link Markets#US_MUNICIPAL_BOND_MARKET}. It only considers call options, and assumes optimal
     * call exercise (i.e. Yield-To-Worst).
     */
    public static final OptionConvention US_MUNICIPAL = ONLY_OPTIMAL_CALLS;
}
