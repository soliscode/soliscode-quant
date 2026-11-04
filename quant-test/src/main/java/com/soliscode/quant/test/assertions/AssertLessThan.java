package com.soliscode.quant.test.assertions;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import static org.junit.jupiter.api.AssertionFailureBuilder.assertionFailure;

/// A collection of utility methods that support asserting that a value is less than another value.
public final class AssertLessThan {

    private AssertLessThan() {}

    /// Asserts that `actual` is less than `limit`, as ordered by [Comparable#compareTo]. The reference value comes
    /// first and the value tested second, as in the other assertions.
    /// @param limit the value that `actual` must be less than.
    /// @param actual the value being tested.
    /// @param <T> the type of the values.
    /// @throws org.opentest4j.AssertionFailedError if `actual` is not less than `limit`.
    public static <T extends Comparable<T>> void assertLessThan(final T limit, final T actual) {
        if (actual.compareTo(limit) >= 0) {
            failLessThan(limit, actual, expectedLessThanMessage(limit, actual));
        }
    }

    /// Asserts that `actual` is less than `limit`, as ordered by [Comparable#compareTo]. The reference value comes
    /// first and the value tested second, as in the other assertions.
    /// @param limit the value that `actual` must be less than.
    /// @param actual the value being tested.
    /// @param message the message to include in the exception if the assertion fails.
    /// @param <T> the type of the values.
    /// @throws org.opentest4j.AssertionFailedError if `actual` is not less than `limit`.
    public static <T extends Comparable<T>> void assertLessThan(final T limit, final T actual, final String message) {
        if (actual.compareTo(limit) >= 0) {
            failLessThan(limit, actual, message);
        }
    }

    /// Asserts that `actual` is less than `limit`, as ordered by [Comparable#compareTo]. The reference value comes
    /// first and the value tested second, as in the other assertions.
    /// @param limit the value that `actual` must be less than.
    /// @param actual the value being tested.
    /// @param messageSupplier the supplier of the message to include in the exception if the assertion fails.
    /// @param <T> the type of the values.
    /// @throws org.opentest4j.AssertionFailedError if `actual` is not less than `limit`.
    public static <T extends Comparable<T>> void assertLessThan(final T limit, final T actual,
                                                                final Supplier<String> messageSupplier) {
        if (actual.compareTo(limit) >= 0) {
            failLessThan(limit, actual, messageSupplier);
        }
    }

    private static String expectedLessThanMessage(final Object limit, final Object actual) {
        return "Expected " + actual + " to be less than " + limit;
    }

    private static void failLessThan(final Object limit, final Object actual,
                                     final @Nullable Object messageOrSupplier) {
        assertionFailure()
                .message(messageOrSupplier)
                .expected(limit)
                .actual(actual)
                .buildAndThrow();
    }
}
