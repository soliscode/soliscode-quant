package com.soliscode.quant.collection.view.reversed;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.array.ArrayOps;
import com.soliscode.quant.collection.proxy.ListProxy;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public class ReverseListView<E> extends ListProxy<E> {

    public ReverseListView(@NotNull List<E> original) {
        super(original);
    }

    public int hashCode() {
        int hashCode = 1;
        for (E e : this) {
            hashCode = 31 * hashCode + (e == null ? 0 : e.hashCode());
        }
        return hashCode;
    }

    public String toString() {
        Iterator<E> it = iterator();
        if (! it.hasNext()) {
            return "[]";
        }

        StringBuilder sb = new StringBuilder();
        sb.append('[');
        for (;;) {
            E e = it.next();
            sb.append(e == this ? "(this Collection)" : e);
            if (! it.hasNext()) {
                return sb.append(']').toString();
            }
            sb.append(',').append(' ');
        }
    }

    @Override
    public @NotNull Iterator<E> iterator() {
        return new ReverseListIteratorView<>(origin());
    }

    @Override
    public void forEach(Consumer<? super E> action) {
        for (E e : this) {
            action.accept(e);
        }
    }

    @Override
    public Object @NotNull [] toArray() {
        return ArrayOps.reverse(origin().toArray());
    }

    @Override
    public <T> T @NotNull [] toArray(T @NotNull [] a) {
        return ArrayOps.reverse(origin().toArray(a));
    }

    @Override
    public <T> T[] toArray(IntFunction<T[]> generator) {
        return ArrayOps.reverse(origin().toArray(generator));
    }

    @Override
    public boolean add(E e) {
        origin().addFirst(e);
        return true;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean addAll(@NotNull Collection<? extends E> c) {
        if (c.isEmpty()) {
            return false;
        } else {
            origin().addAll(0, Arrays.asList(ArrayOps.reverse((E[]) c.toArray())));
            return true;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean addAll(int index, @NotNull Collection<? extends E> c) {
        int size = origin().size();
        checkAddIndex(index, size);
        if (c.isEmpty()) {
            return false;
        } else {
            origin().addAll(size - index, Arrays.asList(ArrayOps.reverse((E[]) c.toArray())));
            return true;
        }
    }

    @Override
    public void sort(Comparator<? super E> c) {
        origin().sort(c.reversed());
    }

    @Override
    public E get(int index) {
        int size = origin().size();
        Objects.checkIndex(index, size);
        return origin().get(reverseIndex(index));
    }

    @Override
    public E set(int index, E element) {
        int size = origin().size();
        Objects.checkIndex(index, size);
        return origin().set(reverseIndex(index), element);
    }

    @Override
    public void add(int index, E element) {
        int size = origin().size();
        checkAddIndex(index, size);
        origin().add(size - index, element);
    }

    @Override
    public E remove(int index) {
        int size = origin().size();
        Objects.checkIndex(index, size);
        return origin().remove(reverseIndex(index));
    }

    @Override
    public int indexOf(Object o) {
        int i = origin().lastIndexOf(o);
        if (i >= 0) {
            return reverseIndex(i);
        }
        return -1;
    }

    @Override
    public int lastIndexOf(Object o) {
        int i = origin().indexOf(o);
        if (i >= 0) {
            return reverseIndex(i);
        }
        return -1;
    }

    @Override
    public @NotNull ListIterator<E> listIterator() {
        return new ReverseListIteratorView<>(origin());
    }

    @Override
    public @NotNull ListIterator<E> listIterator(int index) {
        return new ReverseListIteratorView<>(origin(), index);
    }

    @Override
    public @NotNull List<E> subList(int fromIndex, int toIndex) {
        int size = origin().size();
        Objects.checkFromToIndex(fromIndex, toIndex, size);
        return new ReverseListView<>(origin().subList(size - toIndex, size - fromIndex));
    }

    @Override
    public Spliterator<E> spliterator() {
        return Spliterators.spliterator(this, Spliterator.ORDERED);
    }

    @Override
    public Stream<E> stream() {
        return StreamSupport.stream(spliterator(), false);
    }

    @Override
    public Stream<E> parallelStream() {
        return StreamSupport.stream(spliterator(), true);
    }

    @Override
    public void addFirst(E e) {
        origin().addLast(e);
    }

    @Override
    public void addLast(E e) {
        origin().addFirst(e);
    }

    @Override
    public E getFirst() {
        return origin().getLast();
    }

    @Override
    public E getLast() {
        return origin().getFirst();
    }

    @Override
    public E removeFirst() {
        return origin().removeLast();
    }

    @Override
    public E removeLast() {
        return origin().removeFirst();
    }

    @Override
    public List<E> reversed() {
        return origin();
    }

    static void checkAddIndex(int index, int size) {
        if (index < 0 || index > size) {
            throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + size);
        }
    }

    protected int reverseIndex(int i) {
        return size() - i - 1;
    }
}
