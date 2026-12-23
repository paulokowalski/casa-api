package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AlertasDaAgenda.Envio;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoDoCarro;
import com.kowalski.casaapi.veiculo.CuidadoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
class AvisosDoCuidado {

    static final String CHAVES_POR_QUILOMETRAGEM = "cuidado:%:km:%";
    private static final List<Integer> DIAS_ANTES = List.of(30, 7, 0);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CuidadoService cuidados;

    List<Envio> para(Pessoa pessoa, LocalDate hoje) {
        if (!pessoa.ehAdmin()) return List.of();
        return cuidados.emAberto().stream()
                .flatMap(cuidado -> Stream.concat(pelaData(cuidado), pelaQuilometragem(cuidado, hoje)))
                .toList();
    }

    List<String> chavesLiberadas(Pessoa pessoa) {
        if (!pessoa.ehAdmin()) return List.of();
        return cuidados.emAberto().stream().flatMap(AvisosDoCuidado::chavesLiberadas).toList();
    }

    private static Stream<String> chavesLiberadas(CuidadoDoCarro cuidado) {
        return switch (cuidado.porQuilometragem()) {
            case EM_DIA -> Stream.of(chaveDePerto(cuidado), chaveDePassou(cuidado));
            case PROXIMO -> Stream.of(chaveDePassou(cuidado));
            case VENCIDO, SEM_PROXIMA -> Stream.empty();
        };
    }

    private static String chaveDePerto(CuidadoDoCarro cuidado) {
        return "cuidado:" + cuidado.id() + ":km:" + cuidado.proximaKm();
    }

    private static String chaveDePassou(CuidadoDoCarro cuidado) {
        return chaveDePerto(cuidado) + ":passou";
    }

    private static Stream<Envio> pelaData(CuidadoDoCarro cuidado) {
        if (cuidado.proximaData() == null) return Stream.empty();
        return DIAS_ANTES.stream().map(dias -> new Envio(
                "cuidado:" + cuidado.id() + ":" + cuidado.proximaData() + ":" + dias,
                cuidado.proximaData().minusDays(dias).atTime(Alerta.MANHA), texto(cuidado, dias)));
    }

    private static Stream<Envio> pelaQuilometragem(CuidadoDoCarro cuidado, LocalDate hoje) {
        String titulo = FontesDaAgenda.titulo(cuidado);
        return switch (cuidado.porQuilometragem()) {
            case PROXIMO -> Stream.of(new Envio(chaveDePerto(cuidado), hoje.atTime(Alerta.MANHA),
                    "🚗 Está perto: " + titulo + ", pela quilometragem"));
            case VENCIDO -> Stream.of(new Envio(chaveDePassou(cuidado), hoje.atTime(Alerta.MANHA),
                    "🚗 Passou da quilometragem: " + titulo));
            case EM_DIA, SEM_PROXIMA -> Stream.empty();
        };
    }

    private static String texto(CuidadoDoCarro cuidado, int dias) {
        String titulo = FontesDaAgenda.titulo(cuidado);
        return dias == 0 ? "🚗 Vence hoje: " + titulo
                : "🚗 Vence em " + dias + " dias: " + titulo + " (" + DIA.format(cuidado.proximaData()) + ")";
    }
}
