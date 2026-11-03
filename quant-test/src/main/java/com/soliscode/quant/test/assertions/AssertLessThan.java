package com.soliscode.quant.test.assertions;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import static org.junit.jupiter.api.AssertionFailureBuilder.assertionFailure;

/// A collection of utility methods that support asserting that a value is less than another value.
public final class AssertLessThan {

    private AssertLessThan() {}

    /// Asserts that `second` is less than `first`, as ordered by [Comparable#compareTo].
    /// @param first the value that `second` must be less than.
    /// @param second the value being tested.
    /// @param <T> the type of the values.
    /// @throws org.opentest4j.AssertionFailedError if `second` is not less than `first`.
    public static <T extends Comparable<T>> void assertLessThan(final T first, final T second) {
        if (second.compareTo(first) >= 0) {
            failLessThan(first, second, expectedLessThanMessage(first, second));
        }
    }

    /// Asserts that `second` is less than `first`, as ordered by [Comparable#compareTo].
    /// @param first the value that `second` must be less than.
    /// @param second the value being tested.
    /// @param message the message to include in the exception if the assertion fails.
    /// @param <T> the type of the values.
    /// @throws org.opentest4j.AssertionFailedError if `second` is not less than `first`.
    public static <T extends Comparable<T>> void assertLessThan(final T first, final T second, final String message) {
        if (second.compareTo(first) >= 0) {
            failLessThan(first, second, message);
        }
    }

    /// Asserts that `second` is less than `first`, as ordered by [Comparable#compareTo].
    /// @param first the value that `second` must be less than.
    /// @param second the value being tested.
    /// @param messageSupplier the supplier of the message to include in the exception if the assertion fails.
    /// @param <T> the type of the values.
    /// @throws org.opentest4j.AssertionFailedError if `second` is not less than `first`.
    public static <T extends Comparable<T>> void assertLessThan(final T first, final T second,
                                                                final Supplier<String> messageSupplier) {
        if (second.compareTo(first) >= 0) {
            failLessThan(first, second, messageSupplier);
        }
    }

    private static String expectedLessThanMessage(final Object first, final Object second) {
        return "Expected " + second + " to be less than " + first;
    }

    private static void failLessThan(final Object first, final Object second,
                                     final @Nullable Object messageOrSupplier) {
        assertionFailure()
                .message(messageOrSupplier)
                .expected(first)
                .actual(second)
                .buildAndThrow();
    }
}
