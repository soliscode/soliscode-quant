/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.adjust;

import java.util.Collection;
import java.util.List;

import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.NoDateAdjustment;

/**
 * This class contains all the most common date adjustment methodologies for
 * moving payments that occur on holidays to business dates. Each constant provided
 * will be a singleton instance of the date adjustment methodology.
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class DateAdjustments {

    /**
     * Will always return the same date that is provided, even if the date is a business date based upon the
     * provided calendar.
     * @see NoDateAdjustment
     */
    public static final DateAdjustment NONE = NoDateAdjustment.INSTANCE;

    /**
     * Will always return the next business date after the payment date provided.
     * @see FollowingBusinessDay
     */
    public static final DateAdjustment FOLLOWING = new FollowingBusinessDay(false);

    /**
     * Will always return the previous business date after the payment date provided.
     * @see PrecedingBusinessDay
     */
    public static final DateAdjustment PRECEDING = new PrecedingBusinessDay(false);

    /**
     * Will always return the nearest date to the payment date provided.
     * @see NearestBusinessDay
     */
    public static final DateAdjustment NEAREST = new NearestBusinessDay();

    /**
     * Will return the following business date unless it is in a different month than the
     * payment date, then it will return the previous business date in the same month.
     * @see FollowingBusinessDay
     */
    public static final DateAdjustment MODIFIED_FOLLOWING = new FollowingBusinessDay(true);

    /**
     * Will return the previous business date unless it is in a different month than the
     * payment date, then it will return the following business date in the same month.
     * @see PrecedingBusinessDay
     */
    public static final DateAdjustment MODIFIED_PRECEDING = new PrecedingBusinessDay(true);

    /**
     * Will return the default date adjustment, which is {@code FOLLOWING}.
     * @see FollowingBusinessDay
     */
    public static final DateAdjustment DEFAULT = FOLLOWING;

    private static final List<DateAdjustment> VALUES = List.of(NONE, FOLLOWING, PRECEDING, NEAREST, MODIFIED_FOLLOWING,
        MODIFIED_PRECEDING);

    private DateAdjustments() {
    }

    /**
     * Gets all the date adjustment values.
     * @return A collection of the date adjustment values.
     */
    public static Collection<DateAdjustment> values() {
        return VALUES;
    }
}
