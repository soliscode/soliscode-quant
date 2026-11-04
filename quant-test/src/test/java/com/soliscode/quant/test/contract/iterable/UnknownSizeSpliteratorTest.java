/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.soliscode.quant.test.contract.iterable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

import org.junit.jupiter.api.DisplayName;

import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.contract.support.WithIntegerElement;
import com.soliscode.quant.test.provider.CollectionProvider;
import com.soliscode.quant.test.provider.FunctionalCollectionProvider;

/// Runs [SpliteratorContract] on an iterable whose spliterator is not `SIZED`: the default
/// [Iterable#spliterator], whose estimated size is unknown (`Long.MAX_VALUE`) and stays so after a split.
/// [java.util.Spliterator#trySplit] allows that: the size before a split must be greater than or equal to,
/// not greater than, the size of each part after it.
@DisplayName("SpliteratorContract on a spliterator of unknown size")
public class UnknownSizeSpliteratorTest extends AbstractTest
        implements SpliteratorContract<Integer, UnknownSizeSpliteratorTest.UnknownSize<Integer>>, WithIntegerElement {

    @Override
    public CollectionProvider<Integer, UnknownSize<Integer>> provider() {
        return new FunctionalCollectionProvider<>(() -> new UnknownSize<>(List.of()),
                (u) -> new UnknownSize<>(u.elements), (c) -> new UnknownSize<>(c), elementProvider());
    }

    /// An iterable that keeps the default spliterator, of unknown size.
    /// @param <E> the element type.
    public static final class UnknownSize<E> implements Iterable<E> {
        private final List<E> elements;

        UnknownSize(final Collection<E> c) {
            this.elements = new ArrayList<>(c);
        }

        @Override
        public Iterator<E> iterator() {
            return elements.iterator();
        }
    }
}
