package com.soliscode.quant.collection.view.reversed;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.list.SortedList;

import java.util.Comparator;

public class ReverseSortedListView<E> extends ReverseListView<E> implements SortedList<E> {

    final SortedList<E> sorted;

    public ReverseSortedListView(SortedList<E> sorted) {
        super(sorted);
        this.sorted = sorted;
    }


    @Override
    public Comparator<? super E> comparator() {
        return sorted.comparator().reversed();
    }

    @Override
    public int search(E e) {
        int i = sorted.search(e);
        if (i >= 0) {
            return reverseIndex(i);
        }
        return sorted.size() + i - 1;
     }

    @Override
    public E lower(E e) {
        return sorted.higher(e);
    }

    @Override
    public int lowerIndex(E e) {
        return sorted.higherIndex(e);
    }

    @Override
    public E floor(E e) {
        return sorted.ceiling(e);
    }

    @Override
    public int floorIndex(E e) {
        return sorted.ceilingIndex(e);
    }

    @Override
    public E ceiling(E e) {
        return sorted.floor(e);
    }

    @Override
    public int ceilingIndex(E e) {
        return sorted.floorIndex(e);
    }

    @Override
    public E higher(E e) {
        return sorted.lower(e);
    }

    @Override
    public int higherIndex(E e) {
        return sorted.lowerIndex(e);
    }

    @Override
    public SortedList<E> descendingList() {
        return sorted;
    }

    @Override
    public @NotNull SortedList<E> subList(int fromIndex, int toIndex) {
        return sorted.subList(reverseIndex(toIndex), reverseIndex(fromIndex));
    }

    @Override
    public SortedList<E> subList(E from, boolean fromInclusive, E to, boolean toInclusive) {
        int fromIndex = Math.min(fromInclusive ? lowerIndex(from) : higherIndex(from), 0);
        int toIndex = toInclusive ? higherIndex(to) : lowerIndex(to);
        if (toIndex > fromIndex) {
            throw new IllegalArgumentException();
        } else {
            return subList(fromIndex, toIndex);
        }
    }

    @Override
    public SortedList<E> subList(E from, E to) {
        return subList(from, true, to, false);
    }

    @Override
    public SortedList<E> headList(E to, boolean inclusive) {
        int toIndex = inclusive ? higherIndex(to) : lowerIndex(to);
        return subList(0, toIndex);
    }

    @Override
    public SortedList<E> headList(E to) {
        return headList(to, false);
    }

    @Override
    public SortedList<E> tailList(E from, boolean inclusive) {
        int fromIndex = Math.min(inclusive ? lowerIndex(from) : higherIndex(from), 0);
        return subList(fromIndex, size());
    }

    @Override
    public SortedList<E> tailList(E from) {
        return tailList(from, true);
    }
}
