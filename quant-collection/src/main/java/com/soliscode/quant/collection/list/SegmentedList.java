package com.soliscode.quant.collection.list;

import org.jetbrains.annotations.Contract;

import java.util.*;

public class SegmentedList<E> extends AbstractList<E>
        implements List<E>, RandomAccess, Cloneable, java.io.Serializable{

    @java.io.Serial
    private static final long serialVersionUID = 1L;

    private static final int DEFAULT_SEGMENT_TABLE_CAPACITY = 64;
    private static final int DEFAULT_SEGMENT_CAPACITY = 64;

    private Object[][] segmentTable;
    /// The number of segments in the segment table.
    private int tableSize;

    private final int segmentCapacity;

    private int lastSegment;

    /// The size of the last segment that contains any elements.
    private int lastSegmentSize;

    /// The number of elements the segmented list contains.
    private int size;

    /// Constructs an empty list with an initial capacity of {@value DEFAULT_SEGMENT_CAPACITY}
    public SegmentedList() {
        this(DEFAULT_SEGMENT_TABLE_CAPACITY * DEFAULT_SEGMENT_CAPACITY, DEFAULT_SEGMENT_CAPACITY);
    }

    /// Constructs an empty list with the specified initial capacity ans segment size.
    ///
    /// @param  initialCapacity  the initial capacity of the list
    /// @param  segmentCapacity the capacity of each segment of the data store.
    /// @throws IllegalArgumentException if the specified initial capacity is negative or if the segment capacity is
    ///                                  less than one (1).
    public SegmentedList(final int initialCapacity, final int segmentCapacity) {
        if (initialCapacity < 0) {
            throw new IllegalArgumentException("Illegal Capacity: " + initialCapacity);
        }
        if (segmentCapacity < 1) {
            throw new IllegalArgumentException("Illegal Segment Capacity: " + segmentCapacity);
        }
        this.segmentCapacity = segmentCapacity;
        this.segmentTable = new Object[Math.ceilDiv(initialCapacity, segmentCapacity)][];
        this.tableSize = 0;
        this.lastSegment = 0;
        this.lastSegmentSize = 0;
        this.size = 0;
    }

    @SuppressWarnings("unchecked")
    private E elementData(int index) {
        return (E) segmentTable[index / segmentCapacity][index % segmentCapacity];
    }

    private E setElementData(int index, E value) {
        E oldValue = elementData(index);
        segmentTable[index / segmentCapacity][index % segmentCapacity] = value;
        return oldValue;
    }

    /// Increases the capacity to ensure that it can hold at least the
    /// number of elements specified by the minimum capacity argument.
    ///
    /// @param minCapacity the desired minimum capacity
    /// @throws OutOfMemoryError if minCapacity is less than zero
    @Contract(mutates = "this")
    private void ensureCapacity(int minCapacity) {
        if (minCapacity < 0) {
            throw new OutOfMemoryError();
        }
        int oldCapacity = tableSize * segmentCapacity;
        if (minCapacity > oldCapacity) {
            // Check that the table is large enough to hold the segments required for the new capacity
            int minTableCapacity = Math.ceilDiv(minCapacity, segmentCapacity);
            if (segmentTable.length < minTableCapacity) {
                segmentTable = Arrays.copyOf(segmentTable, minTableCapacity);
            }
            // Add any additional segments that are required
            for (int i = tableSize; i < minTableCapacity; i++) {
                segmentTable[i] = new Object[segmentCapacity];
            }
            tableSize = minTableCapacity;
        }
    }

    @Contract(mutates = "this")
    private void increaseSize(int newSize) {
        if (newSize < size) {
            throw new IllegalArgumentException();
        }
        if (newSize > size) {
            ensureCapacity(newSize);
            lastSegment = Math.ceilDiv(newSize, segmentCapacity);
            lastSegmentSize = newSize % segmentCapacity;
            size = newSize;
        }
    }

    @Contract(pure = true)
    private String outOfBoundsMsg(int index) {
        return "Index: "+index+", Size: "+ size();
    }


    @Override
    public E get(int index) {
        Objects.checkIndex(index, size);
        return elementData(index);
    }

    @Override
    public int size() {
        return size;
    }

    /// {@inheritDoc}
    ///
    /// @throws UnsupportedOperationException {@inheritDoc}
    /// @throws ClassCastException            {@inheritDoc}
    /// @throws NullPointerException          {@inheritDoc}
    /// @throws IllegalArgumentException      {@inheritDoc}
    /// @throws IndexOutOfBoundsException     {@inheritDoc}
    public E set(int index, E element) {
        Objects.checkIndex(index, size);
        modCount++;
        return setElementData(index, element);
    }

    /// {@inheritDoc}
    ///
    /// @throws IndexOutOfBoundsException     {@inheritDoc}
    public void add(int index, E element) {
        if (index > size || index < 0) {
            throw new IndexOutOfBoundsException(outOfBoundsMsg(index));
        }
        modCount++;
        increaseSize(size + 1);
        // TODO implement
    }

    @Override
    public boolean addAll(int index, Collection<? extends E> c) {
        if (index > size || index < 0) {
            throw new IndexOutOfBoundsException(outOfBoundsMsg(index));
        }
        modCount++;
        increaseSize(size + c.size());
        // TODO implement
    }

    /**
     * {@inheritDoc}
     *
     * @implSpec
     * This implementation always throws an
     * {@code UnsupportedOperationException}.
     *
     * @throws UnsupportedOperationException {@inheritDoc}
     * @throws IndexOutOfBoundsException     {@inheritDoc}
     */
    public E remove(int index) {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns a shallow copy of this {@code ArrayList} instance.  (The
     * elements themselves are not copied.)
     *
     * @return a clone of this {@code ArrayList} instance
     */
    public Object clone() {
        try {
            ArrayList<?> v = (ArrayList<?>) super.clone();
            v.elementData = Arrays.copyOf(elementData, size);
            v.modCount = 0;
            return v;
        } catch (CloneNotSupportedException e) {
            // this shouldn't happen, since we are Cloneable
            throw new InternalError(e);
        }
    }

    /**
     * Removes all of the elements from this list.  The list will be empty after this call returns, but it will
     * retain the same capacity as it had before.
     */
    public void clear() {
        modCount++;
        for(int i = 0; i< tableSize; i++) {
            Arrays.fill(segmentTable[i], null);
        }
        lastSegment = 0;
        lastSegmentSize = 0;
        size = 0;
    }

    /**
     * Trims the capacity of this {@code ArrayList} instance to be the
     * list's current size.  An application can use this operation to minimize
     * the storage of an {@code ArrayList} instance.
     */
    public void trimToSize() {
        modCount++;
        if (size < elementData.length) {
            elementData = (size == 0)
                    ? EMPTY_ELEMENTDATA
                    : Arrays.copyOf(elementData, size);
        }
    }
}
