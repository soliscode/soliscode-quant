/*
 * Copyright 2024 Evan Bergstrom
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

package com.soliscode.quant.collection.view.nulls;

import java.util.Iterator;
import java.util.function.Consumer;

public class PreventNullsIterator<E> implements Iterator<E> {

    private final Iterator<E> iterator;

    public PreventNullsIterator(Iterator<E> iterator) {
        this.iterator = iterator;
    }

    @Override
    public boolean hasNext() {
        // TODO: This needs to figure out if there is another non-null element.
        return iterator.hasNext();
    }

    @Override
    public E next() {
        // TODO: this next() method needs to move to the next non-null element.
        return iterator.next();
    }

    @Override
    public void remove() {
        iterator.remove();
    }

    @Override
    public void forEachRemaining(Consumer<? super E> action) {
        iterator.forEachRemaining((e) -> {
            if (e != null) {
                action.accept(e);
            }
        });
    }
}
