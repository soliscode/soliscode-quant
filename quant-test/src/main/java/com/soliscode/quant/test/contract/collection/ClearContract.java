package com.soliscode.quant.test.contract.collection;

import java.util.Collection;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.test.contract.CollectionMethods;
import com.soliscode.quant.test.contract.support.CollectionContractSupport;

import static com.soliscode.quant.test.assertions.collection.CollectionAssertions.assertIsEmpty;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// This interface tests if a collection class has implemented the `clear()` method
/// correctly.
///
/// @author evanbergstrom
/// @param <E> The element type being tested.
/// @param <C> The collection type being tested.
/// @see Collection#clear
/// @since 1.0
public interface ClearContract<E, C extends Collection<E>> extends CollectionContractSupport<E, C> {

    /// Tests that the `clear()` method works for an empty collection.
    @Test
    @DisplayName("Test clear works for an empty collection")
    default void testClearOnEmptyCollection() {
        Collection<E> collection = provider().emptyInstance();
        if (supportsMethod(CollectionMethods.Clear)) {
            collection.clear();
            assertIsEmpty(collection);
        } else {
            assertThrows(UnsupportedOperationException.class, collection::clear);
        }
    }

    /// Tests that the `clear()` method works for a collection with elements.
    @Test
    @DisplayName("Test clear works for a collection with elements")
    default void testClearOnCollectionWithElements() {
        Collection<E> collection = provider().createSingleton(elementProvider().createInstance());
        if (supportsMethod(CollectionMethods.Clear)) {
            collection.clear();
            assertIsEmpty(collection);
        } else {
            assertThrows(UnsupportedOperationException.class, collection::clear);
        }
    }
}
