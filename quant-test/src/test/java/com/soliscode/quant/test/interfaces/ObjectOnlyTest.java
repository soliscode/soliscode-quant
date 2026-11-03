package com.soliscode.quant.test.interfaces;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.assertions.Assertions;
import com.soliscode.quant.test.contract.object.ObjectContract;
import com.soliscode.quant.test.provider.FunctionalProvider;
import com.soliscode.quant.test.provider.ObjectProvider;

/// Tests for the [ObjectOnly] class.
///
/// @author evanbergstrom
/// @since 1.0
/// @see ObjectOnly
public class ObjectOnlyTest extends AbstractTest implements ObjectContract<ObjectOnly> {

    @Override
    public @NotNull ObjectProvider<ObjectOnly> provider() {
        return new FunctionalProvider<>(ObjectOnly::new, ObjectOnly::new, ObjectOnly::new);
    }

    /// Test that `ObjectOnly` only implements the `Object` interface.
    @Test
    @DisplayName("ObjectOnly only implements the Object interface.")
    public void testObjectIsOnlyInterface() {
        ObjectOnly object = new ObjectOnly();
        Assertions.assertImplementsOnly(Object.class, object);
    }
}
