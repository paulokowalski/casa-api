package com.kowalski.casaapi.crescimento.diario;

import java.time.LocalDate;

public record ConteudoDoRegistro(LocalDate data, TipoRegistro tipo, String texto, String profissional,
                                 LocalDate proximaConsulta, String albumChave, String albumTitulo) {
}
