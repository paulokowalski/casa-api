package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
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
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RetornoRealizadoTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    final RegistroRepository registros = mock(RegistroRepository.class);
    final CriancaService criancas = mock(CriancaService.class);
    final RegistroService service = new RegistroService(registros, criancas, mock(MedicaoService.class),
            mock(MedicaoRepository.class), mock(FotoService.class), mock(AcessoFamilia.class), mock(DiretorioUsuarios.class),
            Clock.fixed(HOJE.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    final Crianca crianca = nova(Crianca.class);

    @BeforeEach
    void crianca() {
        com(crianca, "id", UUID.randomUUID());
        com(crianca, "nascimento", HOJE.minusMonths(4));
        when(registros.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    }

    Registro consultaComRetorno(LocalDate retorno) {
        Registro r = new Registro();
        com(r, "id", UUID.randomUUID());
        com(r, "criancaId", crianca.getId());
        com(r, "data", HOJE.minusDays(30));
        com(r, "tipo", TipoRegistro.CONSULTA);
        com(r, "proximaConsulta", retorno);
        return r;
    }

    static RegistroInput consulta(LocalDate data, LocalDate retorno) {
        return new RegistroInput(data, TipoRegistro.CONSULTA, null, null, retorno, null, null, null, null, null, List.of());
    }

    @Test
    void marcaComoRealizadosOsRetornosPendentesDaData() {
        Registro r = consultaComRetorno(HOJE);
        when(registros.findByCriancaIdAndProximaConsultaAndRetornoRealizadoFalse(crianca.getId(), HOJE)).thenReturn(List.of(r));

        service.marcarRetornoRealizado(crianca.getId(), HOJE);

        assertThat(r.isRetornoRealizado()).isTrue();
        verify(criancas).carregar(crianca.getId(), true);
    }

    @Test
    void semRetornoPendenteNaDataDaNaoEncontrado() {
        when(registros.findByCriancaIdAndProximaConsultaAndRetornoRealizadoFalse(crianca.getId(), HOJE)).thenReturn(List.of());

        assertThatThrownBy(() -> service.marcarRetornoRealizado(crianca.getId(), HOJE))
                .isInstanceOf(NaoEncontradoException.class);
    }

    @Test
    void mudarADataDoRetornoDesfazAMarca() {
        Registro r = consultaComRetorno(HOJE);
        com(r, "retornoRealizado", true);

        service.salvar(crianca, r, consulta(r.getData(), HOJE.plusDays(30)));

        assertThat(r.isRetornoRealizado()).isFalse();
    }

    @Test
    void alterarOutroCampoMantemAMarca() {
        Registro r = consultaComRetorno(HOJE);
        com(r, "retornoRealizado", true);

        service.salvar(crianca, r, consulta(r.getData(), HOJE));

        assertThat(r.isRetornoRealizado()).isTrue();
    }
}
