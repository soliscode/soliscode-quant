package com.soliscode.quant.collection;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.contract.DoesNotPermitNulls;
import com.soliscode.quant.test.contract.collection.CollectionContract;
import com.soliscode.quant.test.contract.support.WithIntegerElement;
import com.soliscode.quant.test.provider.*;
import com.soliscode.quant.test.util.CollectionTestOps;

import java.util.List;

public class CollectionOpsPreventNullsTestContract extends AbstractTest
        implements CollectionContract<Integer, List<Integer>>, WithIntegerElement, DoesNotPermitNulls {

    @Override
    public @NotNull CollectionProvider<Integer, List<Integer>> provider() {
        return CollectionProviders.wrap(CollectionProviders.provideArrayList(Providers.integerProvider()),
                CollectionTestOps::preventNulls);
    }
}
