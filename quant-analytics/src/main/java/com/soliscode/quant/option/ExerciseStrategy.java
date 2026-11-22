/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

/**
 * Used to specify how a calculation will handle embedded options. It will specify if an option will be considered, when
 * it will be considered, and how to handle the cashflow that results from the exercise of the option. There are two
 * components of the strategy:
 * <dl>
 * <dt>{@code ExercisePolicy}</dt>
 * <dd>The exercise policy controls if options are exercised.</dd>
 * <dt>{@code PartialExercisePortion}</dt>
 * <dd>The partial exercise portion controls the amount of an instrument redeemed by a partial redemption option.</dd>
 * </dl>
 * Strategy values are provided combinations of the two components. Not all combinations are useful. The
 * {@code PartialExercisePortion} does not matter if the {@code ExercisePolicy} is set to {@code NEVER}. The values for
 * the useful combinations are:
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see ExercisePolicy
 * @see PartialExercisePortion
 */
public enum ExerciseStrategy {

    /** Do not consider any option exercise when performing calculation. */
    NEVER(ExercisePolicy.NEVER, PartialExercisePortion.NONE),

    /** Assume options will be exercised at the most efficient time for holder of the option. */
    OPTIMAL(ExercisePolicy.OPTIMAL, PartialExercisePortion.NONE),

    /** Always exercise the option at the first opportunity. */
    ALWAYS(ExercisePolicy.ALWAYS, PartialExercisePortion.NONE),

    /**
     * Assume options will be exercised at the most efficient time for holder of the option and assume the proportion
     * of outstanding notional of the bond is applied to holders position.
    */
    OPTIMAL_PROPORTIONAL(ExercisePolicy.OPTIMAL, PartialExercisePortion.PROPORTIONAL),

    /**
     * Always exercise the option at the first opportunity and assume the proportion
     * of outstanding notional of the bond is applied to holders position.
    */
    ALWAYS_PROPORTIONAL(ExercisePolicy.ALWAYS, PartialExercisePortion.PROPORTIONAL),

    /**
     * Assume options will be exercised at the most efficient time for holder of the option and assume the holders
     * entire position will be effected by the exercise of the option.
    */
    OPTIMAL_FULL(ExercisePolicy.OPTIMAL, PartialExercisePortion.FULL),

    /**
     * Always exercise the option at the first opportunity and assume the holders
     * entire position will be effected by the exercise of the option.
    */
    ALWAYS_FULL(ExercisePolicy.ALWAYS, PartialExercisePortion.FULL);

    private final ExercisePolicy policy;
    private final PartialExercisePortion partialPortion;

    ExerciseStrategy(final ExercisePolicy policyArg, final PartialExercisePortion partialPortionArg) {
        this.policy = policyArg;
        this.partialPortion = partialPortionArg;
    }

    /**
     * Returns the exercise policy of this strategy.
     *
     * @return the policy
     */
    public ExercisePolicy getPolicy() {
        return policy;
    }

    /**
     * Returns the partial exercise portion of this strategy.
     *
     * @return the partialPortion
     */
    public PartialExercisePortion getPartialPortion() {
        return partialPortion;
    }

    /**
     * Determines if the option should never be exercised.
     * @return `true` if the policy is to never exercise the option, `false` if it is not.
     */
    public boolean isNever() {
        return policy == ExercisePolicy.NEVER;
    }

    /**
     * Determines if the option should be called optimally for the holder.
     * @return `true` if the policy is to optimally exercise the option, `false` if it is not.
     */
    public boolean isOptimal() {
        return policy == ExercisePolicy.OPTIMAL;
    }

    /**
     * Determines if the option should always be exercised.
     * @return `true` if the policy is to always exercise the option, `false` if it is not.
     */
    public boolean isAlways() {
        return policy == ExercisePolicy.ALWAYS;
    }

    /**
     * Determines if partial call options should never be considered.
     * @return `true` if the policy is to never consider the option, `false` if it is not.
     */
    public boolean isNone() {
        return partialPortion == PartialExercisePortion.NONE;
    }

    /**
     * Determines if partial call options should never be considered proportionally.
     * @return `true` if the policy is to exercise the option proportionally, `false` if it is not.
     */
    public boolean isProportional() {
        return partialPortion == PartialExercisePortion.PROPORTIONAL;
    }

    /**
     * Determines if partial call options should be considered full calls.
     * @return `true` if the policy is to exercise the option fully, `false` if it is not.
     */
    public boolean isFull() {
        return partialPortion == PartialExercisePortion.FULL;
    }
}
