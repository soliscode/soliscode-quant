package com.soliscode.quant.time.calendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.core.util.Preconditions;

/**
 * This is the base class for most holiday calendars. Subclasses only need to define a list of
 * holidays and the rest of the implementation will be provided by this class and the
 * {@link Calendar} interface. It will provide an optimized implementation for holiday
 * lookup for dates between years 2020 and 2060.
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractCalendar implements Calendar {

    /** Sets the minimum year for dates that will use the index. */
    public static final int MIN_INDEX_YEAR = 2020;

    /** Sets the maximum year for dates that will use the index. */
    public static final int MAX_INDEX_YEAR = 2060;

    /** A list of weekend days that are considered holidays. */
    private static final List<DayOfWeek> STANDARD_WEEKEND_DAYS = List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);

    /**
     * An index used to quickly determine if a date is a holiday. This avoids scanning all the holidays for the
     * calendar.
     */
    private volatile @Nullable Set<LocalDate> holidayIndex;

    private final String name;

    /**
     * Default constructor used by subclasses of {@code AbstractCalendar}.
     * @param nameArg The name of the calendar.
     */
    public AbstractCalendar(final String nameArg) {
        Preconditions.notNull(nameArg);
        this.name = nameArg;
    }

    /**
     * Provides a hash code for this object.
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hashCode(name);
    }

    /**
     * Checks if the object is an instance of holiday calendar that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the objects are equal, {@code false} if they are not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof AbstractCalendar other)) {
            return false;
        }
        return Objects.equals(name, other.name);
    }

    /**
     * Gets the string representation of the holiday calendar object.
     *
     * @return the string representation if the object.
     */
    @Override
    public String toString() {
        return getClass().getSimpleName() + " [name=" + name + "]";
    }

    private Set<LocalDate> getHolidayIndex() {
        Set<LocalDate> index = holidayIndex;
        if (index == null) {
            // todo: We should initialize the index in the constructor if possible to make the delay more predictable.
            // Built in full before it is published, so that another thread never sees it half filled.
            index = new HashSet<>();
            for (int year = MIN_INDEX_YEAR; year <= MAX_INDEX_YEAR; year++) {
                for (final Holiday holiday : getHolidays()) {
                    if (holiday.existsInYear(year)) {
                        index.add(holiday.observedDateForYear(year));
                    }
                }
            }
            holidayIndex = index;
        }
        return index;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return name;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DayOfWeek> getWeekendDays() {
        return STANDARD_WEEKEND_DAYS;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        if (isWeekendDay(date)) {
            return true;
        } else {
            int year = date.getYear();
            if (year >= MIN_INDEX_YEAR && year <= MAX_INDEX_YEAR) {
                return getHolidayIndex().contains(date);
            } else {
                for (final Holiday holiday : getHolidays()) {
                    if (holiday.isObserved(date)) {
                        return true;
                    }
                }
                return false;
            }
        }
    }
}
