package com.soliscode.quant.collection.view.reversed;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.ListIterator;

public class ReverseListIteratorView<E> implements ListIterator<E> {

    private final @NotNull List<E> list;
    private final @NotNull ListIterator<E> original;

    public ReverseListIteratorView(@NotNull List<E> list) {
        this.list = list;
        this.original = list.listIterator(list.size());
    }

    public ReverseListIteratorView(@NotNull List<E> list, int pos) {
        if (pos < 0 || pos > list.size())
            throw new IndexOutOfBoundsException();
        this.list = list;
        this.original = list.listIterator(list.size() - pos);
    }

    @Override
    public boolean hasNext() {
        return original.hasPrevious();
    }

    @Override
    public E next() {
        return original.previous();
    }

    @Override
    public boolean hasPrevious() {
        return original.hasNext();
    }

    @Override
    public E previous() {
        return original.next();
    }

    @Override
    public int nextIndex() {
        return list.size() - original.nextIndex();
    }

    @Override
    public int previousIndex() {
        return original.nextIndex() - 1;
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
        original.previous();
    }
}
