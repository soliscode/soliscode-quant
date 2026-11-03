package com.soliscode.quant.collection.view.sync;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.list.SortedList;

import java.io.Serial;
import java.io.Serializable;
import java.util.Iterator;
import java.util.Spliterator;
import java.util.function.Consumer;

/// A wrapper class for iterable objects that synchronizes all of the operations on the wrapped instance.
/// @param <E> the element type
/// @author evanbergstrom
/// @since 1.0
public class SynchronizedIterableView<E> implements Iterable<E>, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Iterable<E> iterable;
    private final Object mutex;

    /// Creates a synchronization wrapper class for an iterable list. The operations will be synchronized on the
    /// iterable object being wrapped.
    /// @param iterable the iterable to wrap.
    public SynchronizedIterableView(final Iterable<E> iterable) {
        this.iterable = iterable;
        this.mutex= this;
    }

    /// Creates a synchronization wrapper class for an iterable list. The operations will be synchronized on the
    /// mutex object specified.
    /// @param iterable the iterable to wrap.
    /// @param mutex the object to use to synchronize the iterable.
    public SynchronizedIterableView(final Iterable<E> iterable, Object mutex) {
        this.iterable = iterable;
        this.mutex= mutex;
    }

    /// {@inheritDoc}
    /// @implNote The returned iterator must be manually synchronized by the user.
    @Override
    public @NotNull Iterator<E> iterator() {
        return iterable.iterator(); // Must be manually synchronized by the user
    }

    /// {@inheritDoc}
    /// @implSpec This method is synchronized on this object or an external mutex.
    @Override
    public void forEach(Consumer<? super E> action) {
        synchronized (mutex) {
            iterable.forEach(action);
        }
    }

    /// {@inheritDoc}
    /// @implNote The returned spliterator must be manually synchronized by the user.
    @Override
    public Spliterator<E> spliterator() {
        return iterable.spliterator(); // Must be manually synchronized by the user
    }
}
