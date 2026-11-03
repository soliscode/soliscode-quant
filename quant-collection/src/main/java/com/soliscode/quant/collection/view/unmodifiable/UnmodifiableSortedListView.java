package com.soliscode.quant.collection.view.unmodifiable;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.list.SortedList;

import java.io.Serial;
import java.io.Serializable;
import java.util.*;
import java.util.function.*;
import java.util.stream.Stream;

/// A view of a [SortedList] object that does not allow any modifications.
///
/// To create an unmodifiable iew of an SortedList, use the `unmodifiableSortedlist` method in the
/// [View][com.soliscode.quant.collection.view.Views] utility class:
/// ```java
/// SortedList<Integer> view = Views.unmodifiableSortedList(iterator);
///```
/// @param <E> the element type.
/// @author evanbergstrom
/// @since 1.0
public class UnmodifiableSortedListView<E> implements SortedList<E>, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    final @NotNull SortedList<E> sorted;

    /// Creates an instance of `UnmodifiableSortedList` tat provides a view on the specified sorted list that does not
    /// allow modification.
    ///
    /// @param sorted The sorted list to create the view on.
    public UnmodifiableSortedListView(final @NotNull SortedList<E> sorted) {
        this.sorted = sorted;
    }

    @Override
    @Contract(pure=true)
    public int size() {
        return sorted.size();
    }

    @Override
    @Contract(pure=true)
    public boolean isEmpty() {
        return sorted.isEmpty();
    }

    @Override
    @Contract(pure=true)
    public boolean contains(final Object o) {
        return sorted.contains(o);
    }

    @Override
    @Contract(pure=true)
    public @NotNull Iterator<E> iterator() {
        return new Iterator<>() {

            private final Iterator<E> iterator = sorted.iterator();

            @Override
            @Contract(pure=true)
            public boolean hasNext() {
                return iterator.hasNext();
            }

            @Override
            @Contract(mutates="this")
            public E next() {
                return iterator.next();
            }

            @Override
            public void remove() {
                throw new UnsupportedOperationException();
            }

            @Override
            @Contract(pure=true)
            public void forEachRemaining(final Consumer<? super E> action) {
                iterator.forEachRemaining(action);
            }
        };
    }

    @Override
    @Contract(pure=true)
    public void forEach(final Consumer<? super E> action) {
        sorted.forEach(action);
    }

    @Override
    @Contract(pure=true)
    public Object @NotNull [] toArray() {
        return sorted.toArray();
    }

    @Override
    @Contract(pure=true)
    public <T> T @NotNull [] toArray(T @NotNull [] a) {
        return sorted.toArray(a);
    }

    @Override
    @Contract(pure=true)
    public <T> T[] toArray(final IntFunction<T[]> generator) {
        return sorted.toArray(generator);
    }

    @Override
    @Contract("_->fail")
    public boolean add(final E e) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_->fail")
    public boolean remove(final Object o) {
        throw new UnsupportedOperationException();
    }

    @SuppressWarnings("SlowListContainsAll")
    @Override
    @Contract(pure=true)
    public boolean containsAll(final @NotNull Collection<?> c) {
        return sorted.containsAll(c);
    }

    @Override
    @Contract("_->fail")
    public boolean addAll(final @NotNull Collection<? extends E> c) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_,_->fail")
    public boolean addAll(final int index, final @NotNull Collection<? extends E> c) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_->fail")
    public boolean removeAll(final @NotNull Collection<?> c) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_->fail")
    public boolean removeIf(final Predicate<? super E> filter) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_->fail")
    public boolean retainAll(final @NotNull Collection<?> c) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_->fail")
    public void replaceAll(final UnaryOperator<E> operator) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_->fail")
    public void sort(final Comparator<? super E> c) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("->fail")
    public void clear() {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract(pure=true)
    public E get(final int index) {
        return sorted.get(index);
    }

    @Override
    @Contract("_,_->fail")
    public E set(final int index, final E element) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_,_->fail")
    public void add(final int index, final E element) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract("_->fail")
    public E remove(final int index) {
        throw new UnsupportedOperationException();
    }

    @Override
    @Contract(pure=true)
    public int indexOf(final Object o) {
        return sorted.indexOf(o);
    }

    @Override
    @Contract(pure=true)
    public int lastIndexOf(final Object o) {
        return sorted.lastIndexOf(o);
    }

    @Override
    @Contract(pure=true)
    public @NotNull ListIterator<E> listIterator() {
        return new UnmodifiableListIterator<>(sorted.listIterator());
    }

    @Override
    @Contract(pure=true)
    public @NotNull ListIterator<E> listIterator(int index) {
        return new UnmodifiableListIterator<>(sorted.listIterator(index));
    }

    private static class UnmodifiableListIterator<E> implements ListIterator<E> {
        private final ListIterator<E> iterator;

        public UnmodifiableListIterator(ListIterator<E> iterator) {
            this.iterator = iterator;
        }

        @Override
        @Contract(pure=true)
        public boolean hasNext() {
            return iterator.hasNext();
        }

        @Override
        @Contract(mutates="this")
        public E next() {
            return iterator.next();
        }

        @Override
        @Contract(pure=true)
        public boolean hasPrevious() {
            return iterator.hasPrevious();
        }

        @Override
        @Contract(mutates="this")
        public E previous() {
            return iterator.previous();
        }

        @Override
        @Contract(pure=true)
        public int nextIndex() {
            return iterator.nextIndex();
        }

        @Override
        @Contract(pure=true)
        public int previousIndex() {
            return iterator.previousIndex();
        }

        @Override
        @Contract("->fail")
        public void remove() {
            throw new UnsupportedOperationException();
        }

        @Override
        @Contract(pure=true)
        public void forEachRemaining(Consumer<? super E> action) {
            ListIterator.super.forEachRemaining(action);
        }

        @Override
        @Contract("_->fail")
        public void set(E e) {
            throw new UnsupportedOperationException();
        }

        @Override
        @Contract("_->fail")
        public void add(E e) {
            throw new UnsupportedOperationException();
        }
    }

    @Override
    public @NotNull Comparator<? super E> comparator() {
        return sorted.comparator();
    }

    @Override
    public int search(final E e) {
        return sorted.search(e);
    }

    @Override
    public E lower(final E e) {
        return sorted.lower(e);
    }

    @Override
    public int lowerIndex(final E e) {
        return sorted.lowerIndex(e);
    }

    @Override
    public E floor(final E e) {
        return sorted.floor(e);
    }

    @Override
    public int floorIndex(final E e) {
        return sorted.floorIndex(e);
    }

    @Override
    public E ceiling(final E e) {
        return sorted.ceiling(e);
    }

    @Override
    public int ceilingIndex(final E e) {
        return sorted.ceilingIndex(e);
    }

    @Override
    public E higher(final E e) {
        return sorted.higher(e);
    }

    @Override
    public int higherIndex(E e) {
        return sorted.higherIndex(e);
    }

    @Override
    public SortedList<E> descendingList() {
        return sorted.descendingList();
    }

    @Override
    public @NotNull SortedList<E> subList(int fromIndex, int toIndex) {
        return new UnmodifiableSortedListView<>(sorted.subList(fromIndex, toIndex));
    }

    @Override
    public Spliterator<E> spliterator() {
        return SortedList.super.spliterator();
    }

    @Override
    public Stream<E> stream() {
        return SortedList.super.stream();
    }

    @Override
    public Stream<E> parallelStream() {
        return SortedList.super.parallelStream();
    }

    @Override
    public void addFirst(E e) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void addLast(E e) {
        throw new UnsupportedOperationException();
    }

    @Override
    public E getFirst() {
        return sorted.getFirst();
    }

    @Override
    public E getLast() {
        return sorted.getLast();
    }

    @Override
    public E removeFirst() {
        throw new UnsupportedOperationException();
    }

    @Override
    public E removeLast() {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<E> reversed() {
        return SortedList.super.reversed();
    }

    @Override
    public SortedList<E> subList(E from, boolean fromInclusive, E to, boolean toInclusive) {
        return new UnmodifiableSortedListView<>(sorted.subList(from, fromInclusive, to, toInclusive));
    }

    @Override
    public SortedList<E> subList(E from, E to) {
        return new UnmodifiableSortedListView<>(sorted.subList(from, to));
    }

    @Override
    public SortedList<E> headList(E to, boolean inclusive) {
        return new UnmodifiableSortedListView<>(sorted.headList(to, inclusive));
    }

    @Override
    public SortedList<E> headList(E to) {
        return new UnmodifiableSortedListView<>(sorted.headList(to));
    }

    @Override
    public SortedList<E> tailList(E from, boolean inclusive) {
        return new UnmodifiableSortedListView<>(sorted.tailList(from, inclusive));
    }

    @Override
    public SortedList<E> tailList(E from) {
        return new UnmodifiableSortedListView<>(sorted.tailList(from));
    }
}
