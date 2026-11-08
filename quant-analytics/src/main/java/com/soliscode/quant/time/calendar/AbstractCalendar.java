package com.soliscode.quant.time.calendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.util.Preconditions;

/**
 * This is the base class for most holiday calendars. Subclasses only need to define a list of
 * holidays and the rest of the implementation will be provided by this class and the
 * {@link Calendar} interface.
 * <p>
 * Holiday lookups use an index of each year's observed holiday dates, built the first time a date in that year is
 * looked up and kept for the life of the calendar. The index is safe to share between threads: a year's dates are
 * built in full before they are published, and two threads that build the same year at once build equal sets.
 * <p>
 * Two calendars are equal when they have the same rules: the same weekend days and the same holidays, whatever
 * their names or classes. The holidays a subclass returns must therefore not change, and a subclass that decides
 * holidays by more than its weekend days and holidays (an override of {@link #isHoliday(LocalDate)}) must override
 * {@code equals} and {@code hashCode} to match. The library's holidays are values: each holiday class is equal to
 * every instance of itself.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractCalendar implements Calendar {

    /** A list of weekend days that are considered holidays. */
    private static final List<DayOfWeek> STANDARD_WEEKEND_DAYS = List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);

    /** The observed holiday dates of each year looked up so far, by year. */
    private final ConcurrentMap<Integer, Set<LocalDate>> holidayIndex = new ConcurrentHashMap<>();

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
     * Provides a hash code for this object, from its weekend days and holidays.
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(Set.copyOf(getWeekendDays()), Set.copyOf(getHolidays()));
    }

    /**
     * Checks if the object is a holiday calendar with the same rules as this one: the same weekend days and the same
     * holidays, in any order. The names are not compared.
     * @param obj The object to compare
     * @return {@code true} if the objects are equal, {@code false} if they are not.
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof AbstractCalendar other)) {
            return false;
        }
        return Set.copyOf(getWeekendDays()).equals(Set.copyOf(other.getWeekendDays()))
            && Set.copyOf(getHolidays()).equals(Set.copyOf(other.getHolidays()));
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
        }
        return holidayIndex.computeIfAbsent(date.getYear(), this::observedDatesInYear).contains(date);
    }

    /**
     * The observed dates of the holidays that fall in a year. A holiday of the year before or after can be observed
     * in this one (a Saturday January 1 observed on December 31), so those years' holidays are included too.
     */
    private Set<LocalDate> observedDatesInYear(final int year) {
        final Set<LocalDate> dates = new HashSet<>();
        final int first = Math.max(year - 1, LocalDate.MIN.getYear());
        final int last = Math.min(year + 1, LocalDate.MAX.getYear());
        for (int y = first; y <= last; y++) {
            for (final Holiday holiday : getHolidays()) {
                if (holiday.existsInYear(y)) {
                    final LocalDate observed = holiday.observedDateForYear(y);
                    if (observed.getYear() == year) {
                        dates.add(observed);
                    }
                }
            }
        }
        return Set.copyOf(dates);
    }
}
