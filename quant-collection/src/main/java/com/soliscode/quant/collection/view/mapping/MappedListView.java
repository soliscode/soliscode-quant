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

package com.soliscode.quant.collection.view.mapping;

import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.function.Function;

public class MappedListView<E, R> extends AbstractList<R> {

    private final List<E> list;
    private final Function<? super E, ? extends R> mapper;

    public MappedListView(final List<E> list, final Function<? super E, ? extends R> mapper) {
        this.list = list;
        this.mapper = mapper;
    }

    @Override
    public int size() {
        return list.size();
    }

    @Override
    public boolean addAll(@NotNull final Collection<? extends R> c) {
        throw new UnsupportedOperationException();
    }

    @Override
    public R get(final int index) {
        return mapper.apply(list.get(index));
    }
}
