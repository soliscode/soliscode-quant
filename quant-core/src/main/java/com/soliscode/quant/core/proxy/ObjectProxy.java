package com.soliscode.quant.core.proxy;

import org.jetbrains.annotations.NotNull;

public class ObjectProxy {

    private Object object;

    public ObjectProxy(@NotNull Object original) {
        this.object = original;
    }

    public Object original() {
        return object;
    }

    @Override
    public boolean equals(Object obj) {
        return object.equals(obj);
    }

    @Override
    public int hashCode() {
        return object.hashCode();
    }

    @Override
    public String toString() {
        return object.toString();
    }
}
