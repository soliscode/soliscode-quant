/*
 * Copyright 2024 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.soliscode.quant.test.assertions.collection;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;

import com.soliscode.quant.test.interfaces.IterableOnly;

import static org.junit.jupiter.api.AssertionFailureBuilder.assertionFailure;

/// A utility class for assertion classes that assert conditions on iterables.
///
/// @author evanbergstrom
/// @since 1.0.0
public class IterableAssertion {

    /// Creates an instance; for use by subclasses only.
    protected IterableAssertion() {
    }

    /// Fails if the actual iterable is `null`.
    /// @param actual the iterable being tested.
    /// @param messageOrSupplier the message, or the supplier of the message, to include if the assertion fails.
    /// @throws org.opentest4j.AssertionFailedError if `actual` is `null`.
    protected static void assertIterablesNotNull(final Object actual, final @Nullable Object messageOrSupplier) {

        if (actual == null) {
            failIterableIsNull("actual", messageOrSupplier);
        }
    }

    /// Fails if either the expected or the actual iterable is `null`.
    /// @param expected the expected iterable.
    /// @param actual the iterable being tested.
    /// @param messageOrSupplier the message, or the supplier of the message, to include if the assertion fails.
    /// @throws org.opentest4j.AssertionFailedError if `expected` or `actual` is `null`.
    protected static void assertIterablesNotNull(final Object expected, final Object actual,
        final @Nullable Object messageOrSupplier) {

        if (expected == null) {
            failIterableIsNull("expected", messageOrSupplier);
        }
        if (actual == null) {
            failIterableIsNull("actual", messageOrSupplier);
        }
    }

    /// Fails with a reason that names the iterable that is `null`.
    /// @param name the name of the iterable that is `null`.
    /// @param messageOrSupplier the message, or the supplier of the message, to include in the failure.
    /// @throws org.opentest4j.AssertionFailedError always.
    protected static void failIterableIsNull(final String name, final @Nullable Object messageOrSupplier) {
        assertionFailure()
            .message(messageOrSupplier)
            .reason(name + " iterable was <null>")
            .buildAndThrow();
    }

    /// Creates an iterable, that implements only [Iterable], over the elements of an array.
    /// @param elements the elements of the iterable.
    /// @param <E> the element type.
    /// @return an iterable over a copy of the elements.
    /// @throws org.opentest4j.AssertionFailedError if `elements` is `null`.
    protected static <E> Iterable<E> asIterable(final E[] elements) {
        Assertions.assertNotNull(elements);
        return new IterableOnly<>(Arrays.stream(elements).collect(Collectors.toList()));
    }
}
