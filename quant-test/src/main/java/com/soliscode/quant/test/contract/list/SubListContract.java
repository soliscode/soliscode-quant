package com.soliscode.quant.test.contract.list;

import java.util.List;

import com.soliscode.quant.test.contract.support.CollectionContractSupport;

/// This interface tests if a list class has implemented the [subList][List#subList(int, int)] method
/// correctly.
///
/// @param <E> The element type being tested.
/// @param <L> The list type being tested.
/// @author evanbergstrom
/// @since 1.0
/// @see List#subList(int, int)
public interface SubListContract<E, L extends List<E>> extends CollectionContractSupport<E, L> {

    // TODO: Implement tests for the List::subList method.
}
