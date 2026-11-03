package com.soliscode.quant.collection.view.adapter;

import java.util.AbstractCollection;
import java.util.Collection;
import java.util.Iterator;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.collection.IteratorOps;

/// Adapts an iterable to the [Collection] interface, built on the iterable's iterator.
///
/// @param <E> the class of the elements in the iterable.
public class IterableAsCollection<E> extends AbstractCollection<E> {

    private final @NotNull Iterable<E> iterable;

    /// Constructs a collection view of the specified iterable.
    ///
    /// @param iterableArg the iterable to adapt.
    public IterableAsCollection(final @NotNull Iterable<E> iterableArg) {
        this.iterable = iterableArg;
    }

    @Override
    public @NotNull Iterator<E> iterator() {
        return iterable.iterator();
    }

    @Override
    public int size() {
        return IteratorOps.remainingSize(iterable.iterator());
    }

    @Override
    public boolean add(final E e) {
        if (iterable instanceof Collection<E> collection) {
            return collection.add(e);
        }
        throw new UnsupportedOperationException();
    }
}
