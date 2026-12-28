/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.common.core.util.Preconditions;

/**
 * Represents an evaluation of an option on a particular date. The date of the option evaluation is
 * dependent both on the definition of the option and on the structure of the model evaluating the
 * option.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class EmbeddedOptionEval implements Comparable<EmbeddedOptionEval> {

    private final LocalDate date;
    private final EmbeddedOption option;

    /**
     * Creates and instance of `EmbeddedOptionEval`.
     *
     * @param dateArg the date of the evaluation.
     * @param optionArg  the option being evaluated.
     */
    public EmbeddedOptionEval(final LocalDate dateArg, final EmbeddedOption optionArg) {
        Preconditions.notNull(dateArg, "date");
        Preconditions.notNull(optionArg, "option");
        this.date = dateArg;
        this.option = optionArg;
    }

    /**
     * Gets the date of the option evaluation.
     *
     * @return the date
     */
    public LocalDate getDate() {
        return date;
    }

    /**
     * Gets the option being evaluated.
     *
     * @return the option
     */
    public EmbeddedOption getOption() {
        return option;
    }

    /**
     * The hash code for all instances of `EmbeddedOptionEval` will be based on the 'date', and 'option', fields.
     *
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(date, option);
    }

    /**
     * The equality comparison for all instances of `EmbeddedOptionEval` will be based on the 'date', and 'option'
     * fields.
     *
     * @return `true` if the arguments are equal to each other and `false` otherwise.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof EmbeddedOptionEval other)) {
            return false;
        }
        return Objects.equals(date, other.date) && Objects.equals(option, other.option);
    }

    /**
     * Compares this option evaluation to another one based upon the natural ordering of the evaluation dates.
     *
     * @param other Another instance of `EmbeddedOptionEval`.
     * @return a negative integer, zero, or a positive integer as this object is less than, equal to, or greater
     *         than the specified object.
     */
    @Override
    public int compareTo(final EmbeddedOptionEval other) {
        return date.compareTo(other.date);
    }

    /**
     * Returns a string representation of the {@code EmbeddedOptionEval} object.
     * @return a string representation of the object.
     */
    @Override
    public String toString() {
        return "EmbeddedOptionEval [date=" + date + ", option=" + option + "]";
    }
}
