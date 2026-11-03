package com.soliscode.quant.collection.proxy;

import org.jetbrains.annotations.NotNull;

import java.util.ListIterator;

public class ListIteratorProxy<E> implements ListIterator<E> {

    protected final @NotNull ListIterator<E> original;

    public ListIteratorProxy(@NotNull ListIterator<E> original) {
        this.original = original;
    }

    @Override
    public boolean hasNext() {
        return original.hasNext();
    }

    @Override
    public E next() {
        return original.next();
    }

    @Override
    public boolean hasPrevious() {
        return original.hasPrevious();
    }

    @Override
    public E previous() {
        return original.previous();
    }

    @Override
    public int nextIndex() {
        return original.nextIndex();
    }

    @Override
    public int previousIndex() {
        return original.previousIndex();
    }

    @Override
    public void remove() {
        original.remove();
    }

    @Override
    public void set(E e) {
        original.set(e);
    }

    @Override
    public void add(E e) {
        original.add(e);
    }
}
