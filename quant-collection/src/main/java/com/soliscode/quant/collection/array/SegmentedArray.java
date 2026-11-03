package com.soliscode.quant.collection.array;

import java.util.Objects;

public class SegmentedArray<E> {

    private static final int DEFAULT_SEGMENT_TABLE_CAPACITY = 64;

    private Object[][] segmentTable;
    private int segmentLength;
    private int length;

    public SegmentedArray(final int segmentLength, final int length) {
        this.segmentTable= new Object[DEFAULT_SEGMENT_TABLE_CAPACITY][];
        this.segmentLength = segmentLength;
        this.length = DEFAULT_SEGMENT_TABLE_CAPACITY * segmentLength;
    }

    @SuppressWarnings("unchecked")
    public E get(int index) {
        Objects.checkIndex(index, length);
        return (E) segmentTable[index / segmentLength][index % segmentLength];
    }

    public E set(int index, E element) {
        Objects.checkIndex(index, length);
        E oldValue = get(index);
        segmentTable[index / segmentLength][index % segmentLength] = element;
        return oldValue;
    }

    public int length() {
        return length;
    }

    public int segmentLength() {
        return segmentLength;
    }

    public static <E> SegmentedArray<E> arrayCopy(SegmentedArray<E> original, int newLength) {
        throw new UnsupportedOperationException();
    }
}
