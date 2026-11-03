package com.soliscode.quant.collection.view.adapter;

import java.util.Collection;
import java.util.Iterator;
import java.util.Set;

import org.jetbrains.annotations.NotNull;

/// Adapts a collection to the [Set] interface by delegating every operation to the collection. The collection is
/// expected not to contain duplicate elements; this adapter does not check that it does not.
///
/// @param <E> the class of the elements in the collection.
public class CollectonAsSet<E> implements Set<E> {

    private final @NotNull Collection<E> collection;

    /// Constructs a set view of the specified collection.
    ///
    /// @param collectionArg the collection to adapt.
    public CollectonAsSet(final @NotNull Collection<E> collectionArg) {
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
        return collection.contains(o);
    }

    @Override
    public @NotNull Iterator<E> iterator() {
        return collection.iterator();
    }

    @Override
    public Object @NotNull [] toArray() {
        return collection.toArray();
    }

    @Override
    public <T> T @NotNull[] toArray(final T @NotNull [] a) {
        return collection.toArray(a);
    }

    @Override
    public boolean add(final E e) {
        return collection.add(e);
    }

    @Override
    public boolean remove(final Object o) {
        return collection.remove(o);
    }

    @Override
    public boolean containsAll(final @NotNull Collection<?> c) {
        return collection.containsAll(c);
    }

    @Override
    public boolean addAll(final @NotNull Collection<? extends E> c) {
        return collection.addAll(c);
    }

    @Override
    public boolean retainAll(final @NotNull Collection<?> c) {
        return collection.retainAll(c);
    }

    @Override
    public boolean removeAll(final @NotNull Collection<?> c) {
        return collection.remove(c);
    }

    @Override
    public void clear() {
        collection.clear();
    }
}
