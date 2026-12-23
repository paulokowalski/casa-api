package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AlertasDaAgenda.Envio;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoDoCarro;
import com.kowalski.casaapi.veiculo.CuidadoService;
import com.kowalski.casaapi.veiculo.SituacaoDoCuidado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static com.kowalski.casaapi.support.Entidades.com;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AvisosDoCuidadoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 11);
    private static final LocalDate VENCE = LocalDate.of(2027, 1, 10);
    private static final UUID ID = UUID.randomUUID();

    private final CuidadoService cuidados = mock(CuidadoService.class);
    private final AvisosDoCuidado avisos = new AvisosDoCuidado(cuidados);
    private final Pessoa pessoa = new Pessoa();

    @BeforeEach
    void pessoaAdministra() {
        com(pessoa, "papel", Papel.ADMIN);
    }

    private void emAberto(LocalDate data, Integer km, SituacaoDoCuidado porQuilometragem) {
        when(cuidados.emAberto()).thenReturn(List.of(
                new CuidadoDoCarro(ID, "Carro da família", "Revisão", data, km, porQuilometragem)));
    }

    @Test
    void avisaTrintaDiasSeteDiasENoDiaAsOito() {
        emAberto(VENCE, null, SituacaoDoCuidado.SEM_PROXIMA);

        assertThat(avisos.para(pessoa, HOJE)).containsExactly(
                new Envio("cuidado:" + ID + ":2027-01-10:30", LocalDate.of(2026, 12, 11).atTime(8, 0),
                        "🚗 Vence em 30 dias: Revisão · Carro da família (10/01/2027)"),
                new Envio("cuidado:" + ID + ":2027-01-10:7", LocalDate.of(2027, 1, 3).atTime(8, 0),
                        "🚗 Vence em 7 dias: Revisão · Carro da família (10/01/2027)"),
                new Envio("cuidado:" + ID + ":2027-01-10:0", LocalDate.of(2027, 1, 10).atTime(8, 0),
                        "🚗 Vence hoje: Revisão · Carro da família"));
    }

    @Test
    void revisaoPertoPorQuilometragemAvisaSemMostrarOsNumeros() {
        emAberto(null, 50_000, SituacaoDoCuidado.PROXIMO);

        assertThat(avisos.para(pessoa, HOJE)).containsExactly(new Envio("cuidado:" + ID + ":km:50000", HOJE.atTime(8, 0),
                "🚗 Está perto: Revisão · Carro da família, pela quilometragem"));
    }

    @Test
    void revisaoQuePassouDaQuilometragemAvisaMesmoSemTerAvisadoQueEstavaPerto() {
        emAberto(null, 50_000, SituacaoDoCuidado.VENCIDO);

        assertThat(avisos.para(pessoa, HOJE)).containsExactly(new Envio("cuidado:" + ID + ":km:50000:passou",
                HOJE.atTime(8, 0), "🚗 Passou da quilometragem: Revisão · Carro da família"));
    }

    @Test
    void osAvisosPorQuilometragemFicamGuardadosNaLimpezaEOsPorDataNao() {
        emAberto(VENCE, 50_000, SituacaoDoCuidado.PROXIMO);
        var perto = avisos.para(pessoa, HOJE);
        emAberto(null, 50_000, SituacaoDoCuidado.VENCIDO);
        var passou = avisos.para(pessoa, HOJE);
        String guardadas = AvisosDoCuidado.CHAVES_POR_QUILOMETRAGEM.replace("%", ".*");

        assertThat(Stream.concat(perto.stream(), passou.stream()).map(Envio::chave).filter(c -> c.matches(guardadas)))
                .containsExactly("cuidado:" + ID + ":km:50000", "cuidado:" + ID + ":km:50000:passou");
    }

    @Test
    void revisaoQueVoltouAFicarLongeLiberaOsDoisAvisosPorQuilometragem() {
        emAberto(VENCE, 50_000, SituacaoDoCuidado.EM_DIA);

        assertThat(avisos.chavesLiberadas(pessoa))
                .containsExactly("cuidado:" + ID + ":km:50000", "cuidado:" + ID + ":km:50000:passou");
    }

    @Test
    void revisaoQueVoltouAFicarPertoLiberaSoODeQuePassou() {
        emAberto(null, 50_000, SituacaoDoCuidado.PROXIMO);

        assertThat(avisos.chavesLiberadas(pessoa)).containsExactly("cuidado:" + ID + ":km:50000:passou");
    }

    @Test
    void revisaoQuePassouECuidadoSoPorDataNaoLiberamNada() {
        emAberto(null, 50_000, SituacaoDoCuidado.VENCIDO);
        assertThat(avisos.chavesLiberadas(pessoa)).isEmpty();

        emAberto(VENCE, null, SituacaoDoCuidado.SEM_PROXIMA);
        assertThat(avisos.chavesLiberadas(pessoa)).isEmpty();
    }

    @Test
    void revisaoLongePorQuilometragemNaoAvisa() {
        emAberto(null, 50_000, SituacaoDoCuidado.EM_DIA);

        assertThat(avisos.para(pessoa, HOJE)).isEmpty();
    }

    @Test
    void revisaoComDataEQuilometragemAvisaPelosDois() {
        emAberto(VENCE, 50_000, SituacaoDoCuidado.PROXIMO);

        assertThat(avisos.para(pessoa, HOJE)).hasSize(4);
    }

    @Test
    void quemNaoAdministraNaoRecebeNemConsulta() {
        com(pessoa, "papel", Papel.USUARIO);

        assertThat(avisos.para(pessoa, HOJE)).isEmpty();
        assertThat(avisos.chavesLiberadas(pessoa)).isEmpty();
        verifyNoInteractions(cuidados);
    }
}
