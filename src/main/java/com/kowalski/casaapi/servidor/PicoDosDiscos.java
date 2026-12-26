package com.kowalski.casaapi.servidor;

record PicoDosDiscos(Double todos, Double hds) {

    static final PicoDosDiscos SEM_LEITURA = new PicoDosDiscos(null, null);
}
