package com.soliscode.quant.collection;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.set.IdentitySet;

import java.util.*;
import java.util.function.Predicate;

public final class IteratorOps {

    private IteratorOps() {
    }

    @Contract(mutates="param1")
    public static int remainingSize(final @NotNull Iterator<?> i) {
        int s = 0;
        while (i.hasNext()) {
            i.next();
            s++;
        }
        return s;
    }

    public static boolean isEmpty(final @NotNull Iterator<?> i) {
        return !i.hasNext();
    }

    public static void clear(final @NotNull Iterator<?> i) {
        while(i.hasNext()) {
            i.next();
            i.remove();
        }
    }

    @Contract(mutates="param1")
    public static boolean contains(final @NotNull Iterator<?> i, Object value) {
        while (i.hasNext()) {
            if (i.next().equals(value)) {
                return true;
            }
        }
        return false;
    }

    @Contract(mutates="param1")
    public static boolean containsByIdentity(final @NotNull Iterator<?> i, Object value) {
        while (i.hasNext()) {
            if (i.next() == value) {
                return true;
            }
        }
        return false;
    }

    @Contract(mutates="param1")
    public static boolean containsAll(final @NotNull Iterator<?> i, @NotNull Collection<?> c) {
        Collection<?> remaining = new HashSet<>(c);
        while (i.hasNext()) {
            Object e = i.next();
            if (remaining.contains(e)) {
                i.remove();
                remaining.remove(e);
            }
        }
        return remaining.isEmpty();
    }

    @Contract(mutates="param1")
    public static boolean containsAllByIdentity(final @NotNull Iterator<?> i, @NotNull Collection<?> c) {
        Collection<?> remaining = new IdentitySet<>(c);
        while (i.hasNext()) {
            Object e = i.next();
            if (remaining.contains(e)) {
                i.remove();
                remaining.remove(e);
            }
        }
        return remaining.isEmpty();
    }

    @Contract(mutates="param1")
    public static <E> boolean remove(final @NotNull Iterator<? extends E> i, Object o) {
        while (i.hasNext()) {
            if (i.next().equals(o)) {
                i.remove();
                return true;
            }
        }
        return false;
    }

    @Contract(mutates="param1")
    public static boolean removeAll(final @NotNull Iterator<?> i, @NotNull Collection<?> c) {
        boolean removed = false;
        while(i.hasNext()) {
            if (c.contains(i.next())) {
                i.remove();
                removed = true;
            }
        }
        return removed;
    }

    @Contract(mutates="param1")
    public static boolean removeAllByIdentity(final @NotNull Iterator<?> i, @NotNull Collection<?> c) {
        final Collection<?> s = (c instanceof IdentitySet<?>) ? c : new IdentitySet<>(c);
        boolean removed = false;
        while (i.hasNext()) {
            if (s.contains(i.next())) {
                i.remove();
                removed = true;
            }
        }
        return removed;
    }

    @Contract(mutates="param1")
    public static <E> boolean removeIf(final @NotNull Iterator<E> i,
                                       final @NotNull Predicate<? super E> filter) {
        boolean removed = false;
        while (i.hasNext()) {
            if (filter.test(i.next())) {
                i.remove();
                removed = true;
            }
        }
        return removed;
    }

    @Contract(mutates="param1")
    public static <E> E removeFirst(final @NotNull Iterator<E> i) {
        if (i.hasNext()) {
            E e = i.next();
            i.remove();
            return e;
        }
        return null;
    }

    @Contract(mutates="param1")
    public static <E> E removeFirst(final @NotNull Iterator<E> i, final @NotNull Predicate<E> condition) {
        if (i.hasNext()) {
            E e = i.next();
            if (condition.test(e)) {
                i.remove();
                return e;
            }
        }
        return null;
    }


    @Contract(mutates="param1")
    public static <E> boolean retainAll(final @NotNull Iterator<E> i,
                                        @NotNull Collection<?> c) {
        c = CollectionOps.useFastContains(c);
        boolean removed = false;
        while (i.hasNext()) {
            if (!c.contains(i.next())) {
                i.remove();
                removed = true;
            }
        }
        return removed;
    }

    @Contract(mutates="param1")
    public static <E> boolean retainAllByIdentity(final @NotNull Iterator<E> i,
                                                  @NotNull Collection<?> c) {
        c = new IdentitySet<>(c);
        boolean removed = false;
        while (i.hasNext()) {
            if (!c.contains(i.next())) {
                i.remove();
                removed = true;
            }
        }
        return removed;
    }

    @Contract(mutates="param1")
    public static <E> boolean retainIf(final @NotNull Iterator<E> i,
                                       final @NotNull Predicate<? super E> filter) {
        boolean removed = false;
        while (i.hasNext()) {
            if (!filter.test(i.next())) {
                i.remove();
                removed = true;
            }
        }
        return removed;
    }

    @Contract(mutates="param1")
    public static <E> E getFirst(final @NotNull Iterator<E> i) {
        if (i.hasNext()) {
            return i.next();
        }
        return null;
    }

    @Contract(mutates="param1")
    public static <E> E getLast(final @NotNull Iterator<E> i) {
        if (i.hasNext()) {
            E last = i.next();
            if (!i.hasNext()) {
                return last;
            }
        }
        return null;
    }

    public static <E> E findFirst(final @NotNull Iterator<E> i, final @NotNull Predicate<E> condition) {
        if (i.hasNext()) {
            E e = i.next();
            if (condition.test(e)) {
                return e;
            }
        }
        return null;
    }

    public static <E> E findLast(final @NotNull Iterator<E> i, final @NotNull Predicate<E> condition) {
        E last = null;
        if (i.hasNext()) {
            E e = i.next();
            if (condition.test(e)) {
                last = e;
            }
        }
        return last;
    }
}
