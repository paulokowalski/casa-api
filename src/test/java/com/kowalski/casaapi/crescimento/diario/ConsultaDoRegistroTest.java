package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.consulta.ConsultaService;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.RegistroInput;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.foto.FotoService;
import com.kowalski.casaapi.crescimento.identidade.DiretorioUsuarios;
import com.kowalski.casaapi.crescimento.medida.MedicaoRepository;
import com.kowalski.casaapi.crescimento.medida.MedicaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ConsultaDoRegistroTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    static final LocalDate RETORNO = HOJE.plusDays(30);

    final RegistroRepository registros = mock(RegistroRepository.class);
    final ConsultaService consultas = mock(ConsultaService.class);
    final RegistroService service = new RegistroService(registros, mock(CriancaService.class), mock(MedicaoService.class),
            mock(MedicaoRepository.class), mock(FotoService.class), mock(AcessoFamilia.class), mock(DiretorioUsuarios.class),
            Clock.fixed(HOJE.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC), consultas);
    final Crianca crianca = nova(Crianca.class);
    final UUID registroId = UUID.randomUUID();
    final UUID marcadaId = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        com(crianca, "id", UUID.randomUUID());
        com(crianca, "nascimento", HOJE.minusMonths(4));
        when(registros.saveAndFlush(any())).thenAnswer(i -> com((Registro) i.getArgument(0), "id", registroId));
    }

    Registro consultaComRetorno(LocalDate retorno) {
        Registro r = nova(Registro.class);
        com(r, "id", registroId);
        com(r, "criancaId", crianca.getId());
        com(r, "data", HOJE);
        com(r, "tipo", TipoRegistro.CONSULTA);
        com(r, "proximaConsulta", retorno);
        return r;
    }

    RegistroInput registro(TipoRegistro tipo, LocalDate retorno, UUID consultaMarcadaId) {
        return new RegistroInput(HOJE, tipo, "Tudo bem", "Dra. Teste", retorno, null, null, null, null, null, List.of(),
                consultaMarcadaId);
    }

    @Test
    void consultaNovaComRetornoMarcaAProxima() {
        service.salvar(crianca, null, registro(TipoRegistro.CONSULTA, RETORNO, null));

        verify(consultas).definirRetorno(crianca.getId(), registroId, RETORNO, "Dra. Teste");
        verify(consultas, never()).realizar(any(), any(), any());
        verify(consultas, never()).reabrirDo(any());
    }

    @Test
    void consultaQueEraAMarcadaFechaAMarcada() {
        service.salvar(crianca, null, registro(TipoRegistro.CONSULTA, null, marcadaId));

        verify(consultas).realizar(crianca.getId(), marcadaId, registroId);
        verify(consultas, never()).definirRetorno(any(), any(), any(), any());
    }

    @Test
    void consultaMarcadaInvalidaNaoDeixaSalvar() {
        doThrow(new RegraDeNegocioException("Esta consulta já foi registrada")).when(consultas).realizar(any(), any(), any());

        assertThatThrownBy(() -> service.salvar(crianca, null, registro(TipoRegistro.CONSULTA, null, marcadaId)))
                .isInstanceOf(RegraDeNegocioException.class).hasMessage("Esta consulta já foi registrada");
    }

    @Test
    void mudarOuTirarORetornoAcompanhaAMarcada() {
        service.salvar(crianca, consultaComRetorno(RETORNO), registro(TipoRegistro.CONSULTA, RETORNO.plusDays(5), null));
        verify(consultas).definirRetorno(crianca.getId(), registroId, RETORNO.plusDays(5), "Dra. Teste");

        service.salvar(crianca, consultaComRetorno(RETORNO), registro(TipoRegistro.CONSULTA, null, null));
        verify(consultas).definirRetorno(crianca.getId(), registroId, null, "Dra. Teste");
    }

    @Test
    void alterarOutroCampoNaoMexeNaConsultaQueFoiRemarcada() {
        service.salvar(crianca, consultaComRetorno(RETORNO), registro(TipoRegistro.CONSULTA, RETORNO, null));

        verifyNoInteractions(consultas);
    }

    @Test
    void registroQueDeixaDeSerConsultaReabreAMarcadaETiraORetorno() {
        service.salvar(crianca, consultaComRetorno(RETORNO), registro(TipoRegistro.MOMENTO, RETORNO, marcadaId));

        verify(consultas).reabrirDo(registroId);
        verify(consultas).definirRetorno(crianca.getId(), registroId, null, null);
        verify(consultas, never()).realizar(any(), any(), any());
    }

    @Test
    void momentoNovoNaoMexeNasConsultas() {
        service.salvar(crianca, null, registro(TipoRegistro.MOMENTO, null, marcadaId));

        verifyNoInteractions(consultas);
    }
}
