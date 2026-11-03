package com.soliscode.quant.collection.view.adapter;

import org.jetbrains.annotations.NotNull;

import java.util.*;

public class CollectonAsSet<E> implements Set<E> {

    private final @NotNull Collection<E> collection;

    public CollectonAsSet(final @NotNull Collection<E> collection) {
        this.collection = collection;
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
    public boolean contains(Object o) {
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
    public boolean add(E e) {
        return collection.add(e);
    }

    @Override
    public boolean remove(Object o) {
        return collection.remove(o);
    }

    @Override
    public boolean containsAll(@NotNull Collection<?> c) {
        return collection.containsAll(c);
    }

    @Override
    public boolean addAll(@NotNull Collection<? extends E> c) {
        return collection.addAll(c);
    }

    @Override
    public boolean retainAll(@NotNull Collection<?> c) {
        return collection.retainAll(c);
    }

    @Override
    public boolean removeAll(@NotNull Collection<?> c) {
        return collection.remove(c);
    }

    @Override
    public void clear() {
        collection.clear();
    }
}
