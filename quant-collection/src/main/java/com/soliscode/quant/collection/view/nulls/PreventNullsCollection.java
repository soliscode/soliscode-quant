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

import java.util.Collection;
import java.util.Iterator;
import java.util.Objects;

import org.jetbrains.annotations.NotNull;

/// A view of an underlying collection that refuses `null` elements.
///
/// @param <E> the class of the elements in the collection.
public class PreventNullsCollection<E> implements Collection<E> {

    private final Collection<E> collection;

    /// Constructs a view of the specified collection that refuses `null` elements.
    ///
    /// @param collectionArg the collection to view.
    public PreventNullsCollection(final Collection<E> collectionArg) {
        this.collection = collectionArg;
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
        Objects.requireNonNull(o);
        return collection.contains(o);
    }

    @Override
    @NotNull
    public Iterator<E> iterator() {
        return new PreventNullsIterator<>(collection.iterator());
    }

    @Override
    public Object @NotNull [] toArray() {
        return collection.stream().filter(Objects::nonNull).toArray();
    }

    @Override
    public <T> T @NotNull [] toArray(final T @NotNull [] a) {
        // TODO: Filter nulls
        return collection.toArray(a);
    }

    @Override
    public boolean add(final E e) {
        Objects.requireNonNull(e);
        return collection.add(e);
    }

    @Override
    public boolean remove(final Object o) {
        Objects.requireNonNull(o);
        return collection.remove(o);
    }

    @Override
    public boolean containsAll(@NotNull final Collection<?> c) {
        if (collection.contains(null)) {
            throw new NullPointerException();
        }
        return collection.containsAll(c);
    }

    @Override
    public boolean addAll(@NotNull final Collection<? extends E> c) {
        if (collection.contains(null)) {
            throw new NullPointerException();
        }
        return collection.addAll(c);
    }

    @Override
    public boolean removeAll(@NotNull final Collection<?> c) {
        if (collection.contains(null)) {
            throw new NullPointerException();
        }
        return collection.removeAll(c);
    }

    @Override
    public boolean retainAll(@NotNull final Collection<?> c) {
        if (collection.contains(null)) {
            throw new NullPointerException();
        }
        return collection.retainAll(c);
    }

    @Override
    public void clear() {
        collection.clear();
    }

    @Override
    public String toString() {
        return collection.toString();
    }

    @Override
    public int hashCode() {
        return collection.hashCode();
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj == this) {
            return true;
        } else if (obj instanceof PreventNullsCollection<?> prevent) {
            return collection.equals(prevent.collection);
        } else {
            return false;
        }
    }
}
