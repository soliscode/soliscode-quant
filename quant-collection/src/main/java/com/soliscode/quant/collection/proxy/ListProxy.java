package com.soliscode.quant.collection.proxy;

import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.function.UnaryOperator;

/// This class proxies an original List and passes all of the method calls through to the original object.
/// It is used to provide default a implementations when creating a wrapper class for List objects, to avoid
/// code duplication. Classes that extend this class only need to implement methods where the behavior differs
/// from the wrapped object.
///
/// @param <E> The type of the element in the list.
/// @author evanbergstrom
/// @since 1.0
public class ListProxy<E> extends SequencedCollectionProxy<E> implements List<E> {

    private final @NotNull List<E> list;

    /// Creates a proxy List that passes all methods called through to the original list.
    /// @param original the original list being proxied.
    public ListProxy(@NotNull List<E> original) {
        super(original);
        this.list = original;
    }

    @Override
    public @NotNull List<E> origin() {
        return list;
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public boolean addAll(int index, @NotNull Collection<? extends E> c) {
        return list.addAll(index, c);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public void replaceAll(UnaryOperator<E> operator) {
        list.replaceAll(operator);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public void sort(Comparator<? super E> c) {
        list.sort(c);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public E get(int index) {
        return list.get(index);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public E set(int index, E element) {
        return list.set(index, element);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public void add(int index, E element) {
        list.add(index, element);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public E remove(int index) {
        return list.remove(index);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public int indexOf(Object o) {
        return list.indexOf(o);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public int lastIndexOf(Object o) {
        return list.lastIndexOf(o);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public @NotNull ListIterator<E> listIterator() {
        return list.listIterator();
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public @NotNull ListIterator<E> listIterator(int index) {
        return list.listIterator(index);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public @NotNull List<E> subList(int fromIndex, int toIndex) {
        return list.subList(fromIndex, toIndex);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public List<E> reversed() {
        return list.reversed();
    }
}
