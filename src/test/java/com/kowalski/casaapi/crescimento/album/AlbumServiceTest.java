package com.kowalski.casaapi.crescimento.album;

import com.kowalski.casaapi.crescimento.album.AlbumDtos.*;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.diario.Registro;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.RegistroInput;
import com.kowalski.casaapi.crescimento.diario.RegistroService;
import com.kowalski.casaapi.crescimento.diario.TipoRegistro;
import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import com.kowalski.casaapi.crescimento.foto.FotoService;
import com.kowalski.casaapi.crescimento.medida.Medicao;
import com.kowalski.casaapi.crescimento.medida.MedicaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.kowalski.casaapi.support.Entidades.com;
import static com.kowalski.casaapi.support.Entidades.nova;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AlbumServiceTest {

    static final LocalDate NASC = LocalDate.of(2026, 5, 1);
    static final LocalDate HOJE = LocalDate.of(2026, 11, 23);
    static final List<UUID> FOTOS = List.of(UUID.randomUUID());

    final CriancaService criancas = mock(CriancaService.class);
    final RegistroService registros = mock(RegistroService.class);
    final FotoService fotos = mock(FotoService.class);
    final MedicaoRepository medicoes = mock(MedicaoRepository.class);
    final Crianca crianca = nova(Crianca.class);
    final Map<String, Registro> doAlbum = new HashMap<>();

    @BeforeEach
    void preparar() {
        com(crianca, "id", UUID.randomUUID());
        com(crianca, "nascimento", NASC);
        when(criancas.carregar(crianca.getId(), true)).thenReturn(crianca);
        when(criancas.carregar(crianca.getId(), false)).thenReturn(crianca);
        when(registros.doAlbum(crianca.getId())).thenReturn(doAlbum);
        when(fotos.doRegistros(anyList())).thenReturn(Map.of());
        when(medicoes.findByCriancaIdOrderByDataAscCriadoEmAsc(crianca.getId())).thenReturn(List.of());
    }

    AlbumService service(LocalDate hoje) {
        Clock relogio = Clock.fixed(hoje.atTime(12, 0).atZone(ZoneId.of("America/Sao_Paulo")).toInstant(), ZoneId.of("America/Sao_Paulo"));
        return new AlbumService(criancas, registros, fotos, medicoes, relogio);
    }

    static Registro registro(String chave, LocalDate data) {
        Registro r = nova(Registro.class);
        com(r, "id", UUID.randomUUID());
        com(r, "albumChave", chave);
        com(r, "data", data);
        com(r, "tipo", TipoRegistro.MOMENTO);
        return r;
    }

    static Medicao medicao(LocalDate data, Double peso) {
        Medicao m = nova(Medicao.class);
        com(m, "id", UUID.randomUUID());
        com(m, "data", data);
        com(m, "pesoKg", peso);
        return m;
    }

    static FotoResponse foto(UUID registroId) {
        return new FotoResponse(UUID.randomUUID(), null, 10, 10, null, null, null, registroId, false, null);
    }

    private RegistroInput enviado(Registro existente) {
        ArgumentCaptor<RegistroInput> in = ArgumentCaptor.forClass(RegistroInput.class);
        verify(registros).salvar(eq(crianca), eq(existente), in.capture());
        return in.getValue();
    }

    @Test
    void pesoDaMedicaoLigadaAoRegistro() {
        Registro r = registro("mes-3", LocalDate.of(2026, 8, 1));
        Medicao ligada = medicao(LocalDate.of(2026, 8, 1), 6.2);
        com(r, "medicaoId", ligada.getId());

        assertThat(AlbumService.pesoEm(r, List.of(medicao(LocalDate.of(2026, 7, 30), 6.0), ligada))).isEqualTo(6.2);
    }

    @Test
    void semMedicaoLigadaUsaAUltimaPesagemAte21DiasAntes() {
        Registro r = registro("mes-3", LocalDate.of(2026, 8, 1));

        assertThat(AlbumService.pesoEm(r, List.of(medicao(LocalDate.of(2026, 7, 11), 5.8), medicao(LocalDate.of(2026, 7, 20), 6.0),
                medicao(LocalDate.of(2026, 7, 25), null), medicao(LocalDate.of(2026, 8, 2), 6.3)))).isEqualTo(6.0);
        assertThat(AlbumService.pesoEm(r, List.of(medicao(LocalDate.of(2026, 7, 11), 5.8)))).isEqualTo(5.8);
        assertThat(AlbumService.pesoEm(r, List.of(medicao(LocalDate.of(2026, 7, 10), 5.8)))).isNull();
        assertThat(AlbumService.pesoEm(r, List.of(medicao(LocalDate.of(2026, 8, 2), 6.3)))).isNull();
    }

    @Test
    void medicaoLigadaSemPesoCaiNaJanelaDe21Dias() {
        Registro r = registro("mes-3", LocalDate.of(2026, 8, 1));
        Medicao ligada = medicao(LocalDate.of(2026, 8, 1), null);
        com(r, "medicaoId", ligada.getId());

        assertThat(AlbumService.pesoEm(r, List.of(medicao(LocalDate.of(2026, 7, 25), 6.0), ligada))).isEqualTo(6.0);
    }

    @Test
    void chamadaDoMesversarioQuePassouHaAte10DiasSemFoto() {
        Chamada c = AlbumService.chamada(crianca, LocalDate.of(2026, 11, 11), doAlbum, Map.of());

        assertThat(c.chave()).isEqualTo("mes-6");
        assertThat(c.dias()).isEqualTo(-10);
        assertThat(AlbumService.chamada(crianca, LocalDate.of(2026, 11, 12), doAlbum, Map.of())).isNull();
    }

    @Test
    void mesversarioComFotoNaoChama() {
        Registro r = registro("mes-6", LocalDate.of(2026, 11, 1));
        doAlbum.put("mes-6", r);

        assertThat(AlbumService.chamada(crianca, LocalDate.of(2026, 11, 5), doAlbum, Map.of(r.getId(), List.of(foto(r.getId())))))
                .isNull();
        assertThat(AlbumService.chamada(crianca, LocalDate.of(2026, 11, 5), doAlbum, Map.of()).chave()).isEqualTo("mes-6");
    }

    @Test
    void chamadaDoProximoMesversarioAte7DiasAntes() {
        Chamada c = AlbumService.chamada(crianca, LocalDate.of(2026, 11, 24), doAlbum, Map.of());

        assertThat(c.chave()).isEqualTo("mes-7");
        assertThat(c.dias()).isEqualTo(7);
        assertThat(AlbumService.chamada(crianca, HOJE, doAlbum, Map.of())).isNull();
    }

    @Test
    void chamadaNoDiaDoMesversario() {
        Chamada c = AlbumService.chamada(crianca, LocalDate.of(2026, 12, 1), doAlbum, Map.of());

        assertThat(c.chave()).isEqualTo("mes-7");
        assertThat(c.dias()).isZero();
    }

    @Test
    void albumMostraAte45DiasAFrenteEASituacaoDeCadaMes() {
        Registro r = registro("mes-3", LocalDate.of(2026, 8, 1));
        doAlbum.put("mes-3", r);
        when(fotos.doRegistros(anyList())).thenReturn(Map.of(r.getId(), List.of(foto(r.getId()), foto(r.getId()))));
        when(fotos.contar(crianca.getId())).thenReturn(2L);

        AlbumResponse a = service(HOJE).album(crianca.getId());

        Map<String, LugarResponse> mes = a.mesversarios().stream().collect(Collectors.toMap(LugarResponse::chave, Function.identity()));
        assertThat(mes).containsOnlyKeys("nascimento", "mes-1", "mes-2", "mes-3", "mes-4", "mes-5", "mes-6", "mes-7", "mes-8");
        assertThat(mes.get("mes-3").situacao()).isEqualTo(Situacao.FEITO);
        assertThat(mes.get("mes-3").quantidadeFotos()).isEqualTo(2);
        assertThat(mes.get("mes-6").situacao()).isEqualTo(Situacao.PENDENTE);
        assertThat(mes.get("mes-6").dias()).isEqualTo(-22);
        assertThat(mes.get("mes-7").situacao()).isEqualTo(Situacao.FUTURO);
        assertThat(mes.get("mes-8").dias()).isEqualTo(39);
        assertThat(a.mesversariosPassados()).isEqualTo(7);
        assertThat(a.mesversariosComFoto()).isEqualTo(1);
        assertThat(a.totalFotos()).isEqualTo(2);
        assertThat(a.primeirasVezes()).allMatch(p -> p.situacao() == Situacao.PENDENTE);
    }

    @Test
    void mesversarioAte3DiasDeDistanciaEhHoje() {
        Map<String, Situacao> antes = situacoes(LocalDate.of(2026, 11, 28));
        Map<String, Situacao> depois = situacoes(LocalDate.of(2026, 12, 4));
        Map<String, Situacao> passou = situacoes(LocalDate.of(2026, 12, 5));

        assertThat(antes.get("mes-7")).isEqualTo(Situacao.HOJE);
        assertThat(depois.get("mes-7")).isEqualTo(Situacao.HOJE);
        assertThat(passou.get("mes-7")).isEqualTo(Situacao.PENDENTE);
        assertThat(situacoes(LocalDate.of(2026, 11, 27)).get("mes-7")).isEqualTo(Situacao.FUTURO);
    }

    private Map<String, Situacao> situacoes(LocalDate hoje) {
        return service(hoje).album(crianca.getId()).mesversarios().stream()
                .collect(Collectors.toMap(LugarResponse::chave, LugarResponse::situacao));
    }

    @Test
    void salvarEmLugarDesconhecidoEhRecusado() {
        assertThatThrownBy(() -> service(HOJE).salvar(crianca.getId(), "mes-99", new AlbumInput(null, null, null, null, FOTOS)))
                .isInstanceOf(NaoEncontradoException.class);
        verify(registros, never()).salvar(any(), any(), any());
    }

    @Test
    void mesversarioQueJaPassouUsaADataDoMesversario() {
        service(HOJE).salvar(crianca.getId(), "mes-3", new AlbumInput(null, "3 meses!", null, null, FOTOS));

        RegistroInput in = enviado(null);
        assertThat(in.data()).isEqualTo(LocalDate.of(2026, 8, 1));
        assertThat(in.tipo()).isEqualTo(TipoRegistro.MOMENTO);
        assertThat(in.albumChave()).isEqualTo("mes-3");
        assertThat(in.fotoIds()).isEqualTo(FOTOS);
    }

    @Test
    void mesversarioFuturoEPrimeiraVezUsamHoje() {
        service(HOJE).salvar(crianca.getId(), "mes-8", new AlbumInput(null, null, null, null, FOTOS));
        assertThat(enviado(null).data()).isEqualTo(HOJE);

        clearInvocations(registros);
        service(HOJE).salvar(crianca.getId(), "primeira-sorriso", new AlbumInput(null, null, null, null, FOTOS));
        assertThat(enviado(null).data()).isEqualTo(HOJE);
    }

    @Test
    void dataInformadaPrevaleceEAlteracaoMantemADataDoRegistro() {
        service(HOJE).salvar(crianca.getId(), "mes-3", new AlbumInput(LocalDate.of(2026, 8, 3), null, null, null, FOTOS));
        assertThat(enviado(null).data()).isEqualTo(LocalDate.of(2026, 8, 3));

        clearInvocations(registros);
        Registro existente = registro("mes-4", LocalDate.of(2026, 9, 2));
        doAlbum.put("mes-4", existente);
        service(HOJE).salvar(crianca.getId(), "mes-4", new AlbumInput(null, null, null, null, FOTOS));
        assertThat(enviado(existente).data()).isEqualTo(LocalDate.of(2026, 9, 2));
    }

    @Test
    void comPesoViraPesagem() {
        service(HOJE).salvar(crianca.getId(), "mes-3", new AlbumInput(null, null, null, 6.4, FOTOS));

        RegistroInput in = enviado(null);
        assertThat(in.tipo()).isEqualTo(TipoRegistro.PESAGEM);
        assertThat(in.pesoKg()).isEqualTo(6.4);
    }

    @Test
    void alteracaoMantemAsOutrasMedidasDaMedicao() {
        Registro existente = registro("mes-3", LocalDate.of(2026, 8, 1));
        Medicao m = medicao(LocalDate.of(2026, 8, 1), 6.2);
        com(m, "comprimentoCm", 61.0);
        com(m, "perimetroCm", 40.5);
        com(existente, "medicaoId", m.getId());
        com(existente, "tipo", TipoRegistro.PESAGEM);
        doAlbum.put("mes-3", existente);
        when(medicoes.findById(m.getId())).thenReturn(Optional.of(m));

        service(HOJE).salvar(crianca.getId(), "mes-3", new AlbumInput(null, null, null, null, FOTOS));

        RegistroInput in = enviado(existente);
        assertThat(in.tipo()).isEqualTo(TipoRegistro.PESAGEM);
        assertThat(in.pesoKg()).isNull();
        assertThat(in.comprimentoCm()).isEqualTo(61.0);
        assertThat(in.perimetroCm()).isEqualTo(40.5);
    }

    @Test
    void consultaContinuaConsultaComProfissionalERetorno() {
        Registro existente = registro("mes-3", LocalDate.of(2026, 8, 1));
        com(existente, "tipo", TipoRegistro.CONSULTA);
        com(existente, "profissional", "Dra. Ana");
        com(existente, "proximaConsulta", LocalDate.of(2026, 10, 1));
        doAlbum.put("mes-3", existente);

        service(HOJE).salvar(crianca.getId(), "mes-3", new AlbumInput(null, null, null, 6.4, FOTOS));

        RegistroInput in = enviado(existente);
        assertThat(in.tipo()).isEqualTo(TipoRegistro.CONSULTA);
        assertThat(in.profissional()).isEqualTo("Dra. Ana");
        assertThat(in.proximaConsulta()).isEqualTo(LocalDate.of(2026, 10, 1));
    }

    @Test
    void especialMantemONomeQuandoNaoVemOutro() {
        Registro existente = registro("especial-praia01", LocalDate.of(2026, 9, 10));
        com(existente, "albumTitulo", "Primeira praia");
        doAlbum.put("especial-praia01", existente);

        service(HOJE).salvar(crianca.getId(), "especial-praia01", new AlbumInput(null, null, null, null, FOTOS));
        assertThat(enviado(existente).albumTitulo()).isEqualTo("Primeira praia");

        clearInvocations(registros);
        service(HOJE).salvar(crianca.getId(), "especial-praia01", new AlbumInput(null, null, "Praia de novo", null, FOTOS));
        assertThat(enviado(existente).albumTitulo()).isEqualTo("Praia de novo");
    }

    @Test
    void novoEspecialGanhaChaveAleatoriaEUsaHoje() {
        service(HOJE).novoEspecial(crianca.getId(), new AlbumInput(null, null, "Primeira praia", null, FOTOS));

        RegistroInput in = enviado(null);
        assertThat(in.albumChave()).matches("especial-[0-9a-f]{10}");
        assertThat(in.data()).isEqualTo(HOJE);
    }

    @Test
    void excluirApagaORegistroDoLugar() {
        Registro r = registro("mes-3", LocalDate.of(2026, 8, 1));
        doAlbum.put("mes-3", r);

        service(HOJE).excluir(crianca.getId(), "mes-3");

        verify(registros).excluir(crianca, r);
        assertThatThrownBy(() -> service(HOJE).excluir(crianca.getId(), "mes-4"))
                .isInstanceOf(NaoEncontradoException.class).hasMessage("Este lugar do álbum não tem registro");
    }
}
