package com.soliscode.quant.test.collection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;

import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.contract.DoesNotPermitIncompatibleTypes;
import com.soliscode.quant.test.contract.DoesNotPermitNulls;
import com.soliscode.quant.test.contract.list.ListContract;
import com.soliscode.quant.test.contract.support.WithArrayList;
import com.soliscode.quant.test.contract.support.WithIntegerElement;
import com.soliscode.quant.test.provider.CollectionProvider;
import com.soliscode.quant.test.provider.CollectionProviders;
import com.soliscode.quant.test.provider.Providers;
import com.soliscode.quant.test.util.CollectionTestOps;

@DisplayName("Test the TestList interface using an ArrayList")
public class ArrayListTest extends AbstractTest
        implements ListContract<Integer, ArrayList<Integer>>, WithArrayList<Integer>, WithIntegerElement {

    public ArrayListTest() {
    }

    @Nested
    @DisplayName("Test the TestList interface using an ArrayList that is unmodifiable")
    public class UnmodifiableArrayListTest extends AbstractTest
            implements ListContract<Integer, List<Integer>>, WithIntegerElement {

        public UnmodifiableArrayListTest() {
            doesNotSupportModification();
        }

        @Override
        public @NotNull CollectionProvider<Integer, List<Integer>> provider() {
            return CollectionProviders.wrap(CollectionProviders.provideArrayList(Providers.integerProvider()),
                    Collections::unmodifiableList);
        }
    }

    @Nested
    @DisplayName("Test the TestList interface using an ArrayList that does not accept nulls")
    public class NoNullsArrayListContract extends AbstractTest
            implements ListContract<Integer, List<Integer>>, WithIntegerElement, DoesNotPermitNulls {

        @Override
        public @NotNull CollectionProvider<Integer, List<Integer>> provider() {
            return CollectionProviders.wrap(CollectionProviders.provideArrayList(Providers.integerProvider()),
                    CollectionTestOps::preventNulls);
        }
    }

    @Nested
    @DisplayName("Test the TestList interface using an ArrayList that does not permit incompatible types")
    public class CheckedArrayListContract extends AbstractTest
            implements ListContract<Integer, List<Integer>>, WithIntegerElement, DoesNotPermitIncompatibleTypes {

        @Override
        public @NotNull CollectionProvider<Integer, List<Integer>> provider() {
            return CollectionProviders.wrap(CollectionProviders.provideArrayList(Providers.integerProvider()),
                    (c) -> Collections.checkedList(c, Integer.class));
        }
    }
}
