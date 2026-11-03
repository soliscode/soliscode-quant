package com.soliscode.quant.test.collection;

import java.util.HashSet;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.contract.DoesNotPermitDuplicates;
import com.soliscode.quant.test.contract.collection.CollectionContract;
import com.soliscode.quant.test.contract.support.WithIntegerElement;
import com.soliscode.quant.test.provider.CollectionProvider;
import com.soliscode.quant.test.provider.CollectionProviders;

public class HashSetTest extends AbstractTest
        implements CollectionContract<Integer, HashSet<Integer>>, WithIntegerElement, DoesNotPermitDuplicates {

    @Override
    public @NotNull CollectionProvider<Integer, HashSet<Integer>> provider() {
        return CollectionProviders.from(HashSet::new, HashSet::new, HashSet::new, elementProvider());
    }
}
