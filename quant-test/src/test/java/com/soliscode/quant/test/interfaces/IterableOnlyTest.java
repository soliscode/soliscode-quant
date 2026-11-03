package com.soliscode.quant.test.interfaces;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.assertions.Assertions;
import com.soliscode.quant.test.contract.iterable.IterableContract;
import com.soliscode.quant.test.contract.support.WithIntegerElement;
import com.soliscode.quant.test.provider.CollectionProvider;
import com.soliscode.quant.test.provider.FunctionalCollectionProvider;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static com.soliscode.quant.test.assertions.collection.CollectionAssertions.assertContainsAll;
import static com.soliscode.quant.test.assertions.collection.CollectionAssertions.assertIsEmpty;


/// Tests for the [IterableOnly] class.
///
/// @author evanbergstrom
/// @since 1.0
/// @see IterableOnly
@DisplayName("Tests for the IterableOnly class")
public class IterableOnlyTest extends AbstractTest implements IterableContract<Integer, IterableOnly<Integer>>,
        WithIntegerElement {

    @Override
    public @NotNull CollectionProvider<Integer, IterableOnly<Integer>> provider() {
        return new FunctionalCollectionProvider<>(IterableOnly::new, IterableOnly::new,
                (c) -> new IterableOnly<>(new ArrayList<>(c)), elementProvider());
    }

    /// Test that `IterableOnly` only implements the `Iterable` interface.
    @Test
    @DisplayName("IterableOnly only implements the Iterable interface.")
    public void testIterableIsOnlyInterface() {
        Iterable<Integer> iterable = new IterableOnly<>();
        Assertions.assertImplementsOnly(Iterable.class, iterable);
    }

    @Test
    @DisplayName("Test that of with no parameters creates an empty iterable")
    public void testOf0() {
        Iterable<Integer> i = IterableOnly.of();
        assertIsEmpty(i);
    }

    @Test
    @DisplayName("Test that of with one parameters creates an iterable with one element")
    public void testOf1() {
        Iterable<Integer> i = IterableOnly.of(1);
        assertContainsAll(List.of(1), i);
    }

    @Test
    @DisplayName("Test that of with two parameters creates an iterable with two elements")
    public void testOf2() {
        Iterable<Integer> i = IterableOnly.of(1, 2);
        assertContainsAll(List.of(1, 2), i);
    }

    @Test
    @DisplayName("Test that of with three parameters creates an iterable with three elements")
    public void testOf3() {
        Iterable<Integer> i = IterableOnly.of(1, 2, 3);
        assertContainsAll(List.of(1, 2, 3), i);
    }

    @Test
    @DisplayName("Test that of with four parameters creates an iterable with four elements")
    public void testOf4() {
        Iterable<Integer> i = IterableOnly.of(1, 2, 3, 4);
        assertContainsAll(List.of(1, 2, 3, 4), i);
    }

    @Test
    @DisplayName("Test that of works with an array of integer")
    public void testOfWithArray() {
        Iterable<Integer> i = IterableOnly.of(1, 2, 3, 4, 5, 6);
        assertContainsAll(List.of(1, 2, 3, 4, 5, 6), i);
    }
}
