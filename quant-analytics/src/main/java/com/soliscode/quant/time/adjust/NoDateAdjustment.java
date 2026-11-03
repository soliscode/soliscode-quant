package com.soliscode.quant.time.adjust;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Calendar;

/**
 * <p>The class is used to disable date adjustment and leave the payment dates
 * unmodified. It will always return the same date that is provided, even if the date is
 * a business date based upon the provided calendar.</p>
 * <p> This class does not have any state and it designed to be used through a singleton
 * instance provided in the {@link DateAdjustments} class.<p>
 * ```java
 *     DateAdjustment adjust = DateAdjustments.NONE;
 * ```
 * @author evanbergstrom
 * @since 1.0.0
 * @see DateAdjustments
 */
public class NoDateAdjustment implements DateAdjustment {

    /**
     * This class does not have any state and it designed to be used through a singleton
     * instance provided in the {@link DateAdjustments} class.
     */
    NoDateAdjustment() {
    }

    /**
     * Checks if the object is an instance of NoDateAdjustment that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code NoDateAdjustment}, {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        return (obj instanceof NoDateAdjustment);
    }

    /**
     * Provides a hash code for this instance of NoDateAdjustment.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        return Objects.hashCode(getName());
    }

    /**
     * Gets the string representation of the {@code NoDateAdjustment} object.
     *
     * @return the string representation if the object.
     */
    @Override
    public String toString() {
        return "NoDateAdjustment";
    }

    /**
     * {@inheritDoc}
     * For the {@link NoDateAdjustment} class the value returned by this function
     * will be "None"
     */
    @Override
    public String getName() {
        return "None";
    }

    /**
     * {@inheritDoc}
     * For the {@link NoDateAdjustment} class the value returned by this method will always be identical
     * to the date argument. The holiday calendar will not be used.
     */
    @Override
    public LocalDate adjust(final LocalDate date, final Calendar calendar) {
        return date;
    }
}
