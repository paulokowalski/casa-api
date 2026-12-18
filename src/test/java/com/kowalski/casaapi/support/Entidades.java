package com.kowalski.casaapi.support;

import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

public final class Entidades {

    private Entidades() {
    }

    public static <T> T nova(Class<T> tipo) {
        return BeanUtils.instantiateClass(tipo);
    }

    public static <T> T com(T entidade, String campo, Object valor) {
        ReflectionTestUtils.setField(entidade, campo, valor);
        return entidade;
    }
}
