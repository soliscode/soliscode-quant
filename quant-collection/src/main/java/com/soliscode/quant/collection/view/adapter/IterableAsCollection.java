package com.soliscode.quant.collection.view.adapter;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.IteratorOps;

import java.util.*;

public class IterableAsCollection<E> extends AbstractCollection<E> {

    private final @NotNull Iterable<E> iterable;

    public IterableAsCollection(final @NotNull Iterable<E> iterable) {
        this.iterable = iterable;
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
    public boolean add(E e) {
        if (iterable instanceof Collection<E> collection) {
            return collection.add(e);
        }
        throw new UnsupportedOperationException();
    }
}
