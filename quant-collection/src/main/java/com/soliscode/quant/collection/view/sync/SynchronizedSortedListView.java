package com.soliscode.quant.collection.view.sync;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.list.SortedList;
import com.soliscode.quant.collection.view.Views;

import java.io.Serial;
import java.io.Serializable;
import java.util.*;
import java.util.function.*;
import java.util.stream.Stream;

/// A wrapper class for sorted list objects that synchronizes all of the operations on the wrapped instance.
/// @param <E> the element type
/// @author evanbergstrom
/// @since 1.0
public class SynchronizedSortedListView<E> implements SortedList<E>, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final SortedList<E> sorted;
    private final Object mutex;

    /// Creates a synchronization wrapper class for a sorted list. The operations will be synchronized on the list
    /// object being wrapped.
    /// @param sorted the sorted list to wrap.
    public SynchronizedSortedListView(final SortedList<E> sorted) {
        this.sorted = sorted;
        this.mutex= this;
    }

    /// Creates a synchronization wrapper class for a sorted list. The operations will be synchronized on the `mutex`
    /// parameter.
    /// @param sorted the sorted list to wrap.
    /// @param mutex the object to use to synchronize thhe operations.
    public SynchronizedSortedListView(final SortedList<E> sorted, final Object mutex) {
        this.sorted = sorted;
        this.mutex = mutex;
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public int size() {
        synchronized (mutex) {
            return sorted.size();
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean isEmpty() {
        synchronized (mutex) {
            return sorted.isEmpty();
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean contains(final Object o) {
        synchronized (mutex) {
            return sorted.contains(o);
        }
    }

    @Override
    public @NotNull Iterator<E> iterator() {
        return sorted.iterator(); // Must be manually synchronized by the user
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public void forEach(Consumer<? super E> action) {
        synchronized (mutex) {
            sorted.forEach(action);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public Object @NotNull[] toArray() {
        synchronized (mutex) {
            return sorted.toArray();
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public <T> T @NotNull [] toArray(@NotNull T @NotNull [] a) {
        synchronized (mutex) {
            return sorted.toArray(a);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public <T> T @NotNull [] toArray(IntFunction<T[]> generator) {
        return SortedList.super.toArray(generator);
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean add(E e) {
        synchronized (mutex) {
            return sorted.add(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean remove(Object o) {
        synchronized (mutex) {
            return sorted.remove(o);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @SuppressWarnings("SlowListContainsAll")
    @Override
    public boolean containsAll(@NotNull Collection<?> c) {
        synchronized (mutex) {
            return sorted.containsAll(c);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean addAll(@NotNull Collection<? extends E> c) {
        synchronized (mutex) {
            return sorted.addAll(c);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean addAll(int index, @NotNull Collection<? extends E> c) {
        synchronized (mutex) {
            return sorted.addAll(index, c);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean removeAll(@NotNull Collection<?> c) {
        synchronized (mutex) {
            return sorted.removeAll(c);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean removeIf(Predicate<? super E> filter) {
        synchronized (mutex) {
            return sorted.removeIf(filter);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public boolean retainAll(@NotNull Collection<?> c) {
        synchronized (mutex) {
            return sorted.retainAll(c);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public void replaceAll(UnaryOperator<E> operator) {
        synchronized (mutex) {
            sorted.replaceAll(operator);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public void sort(Comparator<? super E> c) {
        synchronized (mutex) {
            sorted.sort(c);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public void clear() {
        synchronized (mutex) {
            sorted.clear();
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E get(int index) {
        synchronized (mutex) {
            return sorted.get(index);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E set(int index, E element) {
        synchronized (mutex) {
            return sorted.set(index, element);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public void add(int index, E element) {
        synchronized (mutex) {
            sorted.add(index, element);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E remove(int index) {
        synchronized (mutex) {
            return sorted.remove(index);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public int indexOf(Object o) {
        synchronized (mutex) {
            return sorted.indexOf(o);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public int lastIndexOf(Object o) {
        synchronized (mutex) {
            return sorted.lastIndexOf(o);
        }
    }

    /// {@inheritDoc}
    /// @apiNote The returned list must be manually synchronized by the user.
    @Override
    public @NotNull ListIterator<E> listIterator() {
        return sorted.listIterator(); // Must be manually synchronized by the user
    }

    /// {@inheritDoc}
    /// @apiNote The returned list must be manually synchronized by the user.
    @Override
    public @NotNull ListIterator<E> listIterator(int index) {
        return sorted.listIterator(index); // Must be manually synchronized by the user
    }

    @Override
    public @NotNull SortedList<E> subList(int fromIndex, int toIndex) {
        synchronized (mutex) {
            return Views.synchronizedSortedList(sorted.subList(fromIndex, toIndex), mutex);
        }
    }

    /// {@inheritDoc}
    /// @implNote The returned iterator must be manually synchronized by the user.
    @Override
    public Spliterator<E> spliterator() {
        return sorted.spliterator(); // Must be manually synchronized by the user
    }

    /// {@inheritDoc}
    /// @implNote The returned stream must be manually synchronized by the user.
    @Override
    public Stream<E> stream() {
        return sorted.stream(); // Must be manually synchronized by the user
    }

    /// {@inheritDoc}
    /// @implNote The returned stream must be manually synchronized by the user.
    @Override
    public Stream<E> parallelStream() {
        return sorted.parallelStream(); // Must be manually synchronized by the user
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public void addFirst(E e) {
        synchronized (mutex) {
            sorted.addFirst(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public void addLast(E e) {
        synchronized (mutex) {
            sorted.addLast(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E getFirst() {
        synchronized (mutex) {
            return sorted.getFirst();
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E getLast() {
        synchronized (mutex) {
            return sorted.getLast();
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E removeFirst() {
        synchronized (mutex) {
            return sorted.removeFirst();
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E removeLast() {
        synchronized (mutex) {
            return sorted.removeLast();
        }
    }

    @Override
    public List<E> reversed() {
        synchronized (mutex) {
            return sorted.reversed();
        }
    }

    /// {@inheritDoc}
    ///
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public @NotNull Comparator<? super E> comparator() {
        synchronized (mutex) {
            return sorted.comparator();
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public int search(E e) {
        synchronized (mutex) {
            return sorted.search(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E lower(E e) {
        synchronized (mutex) {
            return sorted.lower(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public int lowerIndex(E e) {
        synchronized (mutex) {
            return sorted.lowerIndex(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E floor(E e) {
        synchronized (mutex) {
            return sorted.floor(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public int floorIndex(E e) {
        synchronized (mutex) {
            return sorted.floorIndex(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E ceiling(E e) {
        synchronized (mutex) {
            return sorted.ceiling(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public int ceilingIndex(E e) {
        synchronized (mutex) {
            return sorted.ceilingIndex(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public E higher(E e) {
        synchronized (mutex) {
            return sorted.higher(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public int higherIndex(E e) {
        synchronized (mutex) {
            return sorted.higherIndex(e);
        }
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public SortedList<E> descendingList() {
        synchronized (mutex) {
            return sorted.descendingList();
        }
    }

    /// {@inheritDoc}
    /// @implNote The returned list is synchronized on the same mutex as this list.
    @Override
    public SortedList<E> subList(E from, boolean fromInclusive, E to, boolean toInclusive) {
        return new SynchronizedSortedListView<>(sorted.subList(from, fromInclusive, to, toInclusive), mutex);
    }

    /// {@inheritDoc}
    /// @implNote The returned list is synchronized on the same mutex as this list.
    @Override
    public SortedList<E> subList(E from, E to) {
        return new SynchronizedSortedListView<>(sorted.subList(from, to), mutex);
    }

    /// {@inheritDoc}
    /// @implNote The returned list is synchronized on the same mutex as this list.
    @Override
    public SortedList<E> headList(E to, boolean inclusive) {
        return new SynchronizedSortedListView<>(sorted.headList(to, inclusive), mutex);
    }

    /// {@inheritDoc}
    /// @implNote The returned list is synchronized on the same mutex as this list.
    @Override
    public SortedList<E> headList(E to) {
        return new SynchronizedSortedListView<>(sorted.headList(to), mutex);
    }

    /// {@inheritDoc}
    /// @implNote The returned list is synchronized on the same mutex as this list.
    @Override
    public SortedList<E> tailList(E from, boolean inclusive) {
        return new SynchronizedSortedListView<>(sorted.tailList(from, inclusive), mutex);
    }

    /// {@inheritDoc}
    /// @implNote The returned list is synchronized on the same mutex as this list.
    @Override
    public SortedList<E> tailList(E from) {
        return new SynchronizedSortedListView<>(sorted.tailList(from), mutex);
    }
}
