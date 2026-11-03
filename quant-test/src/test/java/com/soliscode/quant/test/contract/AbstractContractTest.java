package com.soliscode.quant.test.contract;

import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DynamicTest;
import org.opentest4j.AssertionFailedError;

import com.soliscode.quant.test.breakable.Break;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

public abstract class AbstractContractTest<E,C extends Iterable<E>> {

    protected <X extends DynamicContract<E,C>> DynamicTest failingTest(final String description, final Break aBreak,
                                      final Consumer<X> test) {
        return dynamicTest(description, () -> {
            assertThrows(AssertionFailedError.class,
                    () -> test.accept(createTest(aBreak)));
        });
    }

    protected abstract <X extends DynamicContract<E,C>> @NotNull X createTest(final Break b);
}
