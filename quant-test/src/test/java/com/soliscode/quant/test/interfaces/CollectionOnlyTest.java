package com.soliscode.quant.test.interfaces;

import java.util.ArrayList;
import java.util.Collection;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.assertions.Assertions;
import com.soliscode.quant.test.contract.collection.CollectionContract;
import com.soliscode.quant.test.contract.support.WithIntegerElement;
import com.soliscode.quant.test.provider.CollectionProvider;
import com.soliscode.quant.test.provider.FunctionalCollectionProvider;

/// Tests for the [CollectionOnly] class.
///
/// @author evanbergstrom
/// @since 1.0
/// @see CollectionOnly
@DisplayName("Tests for the CollectionOnly class")
public class CollectionOnlyTest extends AbstractTest implements CollectionContract<Integer, CollectionOnly<Integer>>,
        WithIntegerElement {

    @Override
    public @NotNull CollectionProvider<Integer, CollectionOnly<Integer>> provider() {
        return new FunctionalCollectionProvider<>(CollectionOnly::new, CollectionOnly::new,
                (c) -> new CollectionOnly<>(new ArrayList<>(c)), elementProvider());
    }

    /// Test that `CollectionOnly` only implements the `Collection` interface.
    @Test
    @DisplayName("CollectionOnly only implements the Collection` interface.")
    public void testCollectionIsOnlyInterface() {
        Collection<Integer> iterable = new CollectionOnly<>();
        Assertions.assertImplementsOnly(Collection.class, iterable);
    }
}
