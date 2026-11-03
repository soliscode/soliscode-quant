package com.soliscode.quant.collection;

import java.util.List;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.contract.DoesNotPermitNulls;
import com.soliscode.quant.test.contract.collection.CollectionContract;
import com.soliscode.quant.test.contract.support.WithIntegerElement;
import com.soliscode.quant.test.provider.CollectionProvider;
import com.soliscode.quant.test.provider.CollectionProviders;
import com.soliscode.quant.test.provider.Providers;
import com.soliscode.quant.test.util.CollectionTestOps;

public class CollectionOpsPreventNullsTestContract extends AbstractTest
        implements CollectionContract<Integer, List<Integer>>, WithIntegerElement, DoesNotPermitNulls {

    @Override
    public @NotNull CollectionProvider<Integer, List<Integer>> provider() {
        return CollectionProviders.wrap(CollectionProviders.provideArrayList(Providers.integerProvider()),
                CollectionTestOps::preventNulls);
    }
}
