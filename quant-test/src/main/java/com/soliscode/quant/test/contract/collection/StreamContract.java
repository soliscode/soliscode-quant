package com.soliscode.quant.test.contract.collection;

import java.util.Collection;
import java.util.Spliterator;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.test.assertions.collection.CollectionAssertions;
import com.soliscode.quant.test.contract.support.CollectionContractSupport;

import static com.soliscode.quant.test.assertions.collection.CollectionAssertions.assertContainsSame;
import static com.soliscode.quant.test.assertions.collection.CollectionAssertions.assertSameSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// This interface tests if a collection class has implemented the `stream()` method
/// correctly and that the iterator that is returned satisfies the [Stream] contract.
///
/// @param <E> The element type being tested.
/// @param <C> The collection type being tested.
/// @author evanbergstrom
/// @see Collection#stream
/// @see Stream
/// @since 1.0
public interface StreamContract<E, C extends Collection<E>> extends CollectionContractSupport<E, C> {

    /// Tests that the `stream` method works for an empty collection.
    @Test
    @DisplayName("The stream method can be called on an empty collection")
    default void testStreamForEmptyCollection() {
        Collection<E> collection = provider().emptyInstance();
        Stream<E> stream = collection.stream();
        assertEquals(0, stream.count());
    }

    /// Tests that the `stream` method works for a collection with elements.
    @Test
    @DisplayName("The stream method can be called on a collection with elements")
    default void testStreamForCollectionWithElements() {
        Collection<E> collection = provider().createInstanceWithUniqueElements();
        Collection<E> elements = collection.stream().toList();
        assertSameSize(collection, elements);
        // Spliterator: a stream of an ORDERED source keeps its encounter order, and any other has no defined order.
        if (collection.spliterator().hasCharacteristics(Spliterator.ORDERED)) {
            CollectionAssertions.assertEquals(collection, elements);
        } else {
            assertContainsSame(collection, elements);
        }
    }

    /// Tests that the `parallelStream` method works for an empty collection.
    @Test
    @DisplayName("The parallelStream method can be called on an empty collection")
    default void testParallelStreamForEmptyCollection() {
        Collection<E> collection = provider().emptyInstance();
        Stream<E> stream = collection.parallelStream();
        assertEquals(0, stream.count());
    }

    /// Tests that the `parallelStream` method works for a collection with elements.
    @Test
    @DisplayName("The parallelStream method can be called on a collection with elements")
    default void testParallelStreamForCollectionWithElements() {
        Collection<E> collection = provider().createInstanceWithUniqueElements();
        Collection<E> elements = collection.parallelStream().toList();
        assertSameSize(collection, elements);
        // Spliterator: a stream of an ORDERED source keeps its encounter order, and any other has no defined order.
        if (collection.spliterator().hasCharacteristics(Spliterator.ORDERED)) {
            CollectionAssertions.assertEquals(collection, elements);
        } else {
            assertContainsSame(collection, elements);
        }
    }
}
