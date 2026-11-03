package com.soliscode.quant.test.contract;

import java.util.Collections;
import java.util.Set;
import java.util.function.BiFunction;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.breakable.Break;
import com.soliscode.quant.test.contract.support.CollectionContractSupport;
import com.soliscode.quant.test.provider.CollectionProvider;
import com.soliscode.quant.test.provider.ObjectProvider;

public abstract class DynamicContract<E,C extends Iterable<E>> extends AbstractTest
            implements CollectionContractSupport<E, C> {

    private final Set<Break> breaks;
    private final BiFunction<ObjectProvider<E>, Set<Break>, CollectionProvider<E, C>> providerCreator;

    DynamicContract(final Break b,
                    final BiFunction<ObjectProvider<E>, Set<Break>, CollectionProvider<E, C>> providerCreatorArg) {
        this.breaks = (b == null) ? Collections.emptySet() : Set.of(b);
        this.providerCreator = providerCreatorArg;
    }

    @Override
    public @NotNull CollectionProvider<E, C> provider() {
        return providerCreator.apply(elementProvider(), breaks);
    }
}
