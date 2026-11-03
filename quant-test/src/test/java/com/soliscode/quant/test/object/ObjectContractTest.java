package com.soliscode.quant.test.object;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;

import com.soliscode.quant.test.AbstractTest;
import com.soliscode.quant.test.contract.object.ObjectContract;
import com.soliscode.quant.test.contract.support.WithString;

@DisplayName("Tests for thhe ObjectContrct test")
public class ObjectContractTest {

    @Nested
    @DisplayName("Test ObjectContract with String class")
    public class TestWithStringClass extends AbstractTest implements ObjectContract<String>, WithString {
    }
}
