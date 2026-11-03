package com.soliscode.quant.collection.proxy;

import java.util.Collection;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.jetbrains.annotations.NotNull;

/// This class proxies an original Collection and passes all of the method calls through to the original object.
/// It is used to provide default a implementations when creating a wrapper class for Collection objects, to avoid
/// code duplication. Classes that extend this class only need to implement methods where the behavior differs
/// from the wrapped object.
///
/// @param <E> The type of the element in the collection.
/// @author evanbergstrom
/// @since 1.0
public class CollectionProxy<E> extends IterableProxy<E> implements Collection<E> {

    private final @NotNull Collection<E> collection;

    /// Creates a proxy Collection that passes all methods called through to the original collection.
    /// @param original the original collection being proxied.
    public CollectionProxy(final @NotNull Collection<E> original) {
        super(original);
        this.collection = original;
    }

    @Override
    public @NotNull Collection<E> origin() {
        return collection;
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public int size() {
        return collection.size();
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean isEmpty() {
        return collection.isEmpty();
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean contains(final Object o) {
        return collection.contains(o);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public Object @NotNull [] toArray() {
        return collection.toArray();
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public  <T> T @NotNull [] toArray(final T @NotNull [] a) {
        return collection.toArray(a);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public <T> T[] toArray(final IntFunction<T[]> generator) {
        return collection.toArray(generator);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean add(final E e) {
        return collection.add(e);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean remove(final Object o) {
        return collection.remove(o);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean containsAll(final @NotNull Collection<?> c) {
        return collection.containsAll(c);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean addAll(final @NotNull Collection<? extends E> c) {
        return collection.addAll(c);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean removeAll(final @NotNull Collection<?> c) {
        return collection.removeAll(c);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean removeIf(final Predicate<? super E> filter) {
        return collection.removeIf(filter);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public boolean retainAll(final @NotNull Collection<?> c) {
        return collection.containsAll(c);
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public void clear() {
        collection.clear();
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public Stream<E> stream() {
        return collection.stream();
    }

    /// {@inheritDoc}
    /// Call the operation on the original collection.
    @Override
    public Stream<E> parallelStream() {
        return collection.parallelStream();
    }
}
