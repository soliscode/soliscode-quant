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
import com.soliscode.quant.core.util.Preconditions;

import java.util.*;
import java.util.function.Function;

public class MappedCollectionView<E, R> implements Collection<R> {

    private final Collection<E> collection;
    private final Function<? super E, ? extends R> mapper;
    private final Function<? super R, ? extends E> unmapper;

    public MappedCollectionView(final @NotNull Collection<E> collection,
                                final @NotNull Function<? super E, ? extends R> mapper) {
        this.collection = Objects.requireNonNull(collection);
        this.mapper = Objects.requireNonNull(mapper);
        this.unmapper = null;
    }

    public MappedCollectionView(final @NotNull Collection<E> collection,
                                final @NotNull Function<? super E, ? extends R> mapper,
                                final Function<? super R, ? extends E> unmapper) {
        Preconditions.notNull(collection, mapper, unmapper);
        this.collection = Objects.requireNonNull(collection);
        this.mapper = Objects.requireNonNull(mapper);
        this.unmapper = unmapper;
    }

    @Override
    public int size() {
        return collection.size();
    }

    @Override
    public boolean isEmpty() {
        return collection.isEmpty();
    }

    @Override
    public boolean contains(final Object o) {
        return collection.contains(o);
    }

    @Override
    @NotNull
    public Iterator<R> iterator() {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'iterator'");
    }

    @Override
    @NotNull
    public Object @NotNull [] toArray() {
        final List<R> mapped = new ArrayList<>(collection.size());
        for (E e : collection) {
            mapped.add(mapper.apply(e));
        }
        return mapped.toArray();
    }

    @Override
    @NotNull
    public <T> T @NotNull [] toArray(@NotNull final T @NotNull [] a) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'toArray'");
    }

    @Override
    public boolean add(final R e) {
        if (unmapper != null) {
            return collection.add(unmapper.apply(e));
        } else {
            throw new UnsupportedOperationException();
        }
    }

    @Override
    public boolean remove(final Object o) {
        if (unmapper != null) {
            @SuppressWarnings("unchecked")
            R r = (R) o;
            return collection.remove(unmapper.apply(r));
        } else {
            throw new UnsupportedOperationException();
        }
    }

    @Override
    public boolean containsAll(final Collection<?> c) {
        for (Object o : c) {
            if (!collection.contains(o)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean addAll(@NotNull final Collection<? extends R> c) {
        if (unmapper != null) {
            boolean changed = false;
            for (R o : c) {
                changed |= collection.add(unmapper.apply(o));
            }
            return changed;
        } else {
            throw new UnsupportedOperationException();
        }
    }

    @Override
    public boolean removeAll(@NotNull final Collection<?> c) {
        if (unmapper != null) {
            boolean changed = false;
            for (Object o : c) {
                @SuppressWarnings("unchecked")
                R r = (R) o;
                changed |= collection.remove(unmapper.apply(r));
            }
            return changed;
        } else {
            throw new UnsupportedOperationException();
        }
    }

    @Override
    public boolean retainAll(@NotNull final Collection<?> c) {
        if (unmapper != null) {
            boolean changed = false;
            Iterator<E> i = collection.iterator();
            while (i.hasNext()) {
                R r = mapper.apply(i.next());
                if (!c.contains(r)) {
                    i.remove();
                    changed = true;
                }
            }
            return changed;
        } else {
            throw new UnsupportedOperationException();
        }
    }

    @Override
    public void clear() {
        collection.clear();
    }
}
