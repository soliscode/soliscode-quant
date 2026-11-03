package com.soliscode.quant.collection.proxy;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.list.SortedList;

import java.util.*;

/// This class proxies an original sorted List and passes all of the method calls through to the original object.
/// It is used to provide default a implementations when creating a wrapper class for SortedList objects, to avoid
/// code duplication. Classes that extend this class only need to implement methods where the behavior differs
/// from the wrapped object.
///
/// @param <E> The type of the element in the sorted list.
/// @author evanbergstrom
/// @since 1.0
public class SortedListProxy<E> extends ListProxy<E> implements SortedList<E> {

    private final @NotNull SortedList<E> sorted;

    /// Creates a proxy List that passes all methods called through to the original list.
    /// @param original the original list being proxied.
    public SortedListProxy(@NotNull SortedList<E> original) {
        super(original);
        this.sorted = original;
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public @NotNull SortedList<E> origin() {
        return sorted;
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public Comparator<? super E> comparator() {
        return sorted.comparator();
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public int search(E e) {
        return sorted.search(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public E lower(E e) {
        return sorted.lower(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public int lowerIndex(E e) {
        return sorted.lowerIndex(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public E floor(E e) {
        return sorted.lower(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public int floorIndex(E e) {
        return sorted.floorIndex(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public E ceiling(E e) {
        return sorted.ceiling(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public int ceilingIndex(E e) {
        return sorted.ceilingIndex(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public E higher(E e) {
        return sorted.higher(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public int higherIndex(E e) {
        return sorted.higherIndex(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public SortedList<E> descendingList() {
        return sorted.descendingList();
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public @NotNull SortedList<E> subList(int fromIndex, int toIndex) {
        return sorted.subList(fromIndex, toIndex);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public SortedList<E> subList(E from, boolean fromInclusive, E to, boolean toInclusive) {
        return sorted.subList(from, fromInclusive, to, toInclusive);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public SortedList<E> subList(E from, E to) {
        return sorted.subList(from, to);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public SortedList<E> headList(E to, boolean inclusive) {
        return sorted.headList(to, inclusive);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public SortedList<E> headList(E to) {
        return sorted.headList(to);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public SortedList<E> tailList(E from, boolean inclusive) {
        return sorted.tailList(from, inclusive);
    }

    /// {@inheritDoc}
    /// Call the operation on the original list.
    @Override
    public SortedList<E> tailList(E from) {
        return sorted.tailList(from);
    }
}
