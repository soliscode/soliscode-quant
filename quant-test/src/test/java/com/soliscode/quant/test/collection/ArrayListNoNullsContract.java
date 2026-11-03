package com.soliscode.quant.test.collection;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.contract.DoesNotPermitNulls;
import com.soliscode.quant.test.contract.list.ListContract;
import com.soliscode.quant.test.contract.support.WithIntegerElement;
import com.soliscode.quant.test.provider.*;

import java.util.ArrayList;

public class ArrayListNoNullsContract extends AbstractTest
        implements ListContract<Integer, ArrayList<Integer>>, WithIntegerElement, DoesNotPermitNulls {

    @Override
    public @NotNull CollectionProvider<Integer, ArrayList<Integer>> provider() {
        return CollectionProviders.provideArrayList(elementProvider());
    }
}
