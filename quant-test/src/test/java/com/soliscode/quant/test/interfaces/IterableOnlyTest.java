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
}
