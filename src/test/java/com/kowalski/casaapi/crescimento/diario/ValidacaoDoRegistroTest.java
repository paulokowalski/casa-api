package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.ItemLinhaDoTempo;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.LinhaDoTempoResponse;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.RegistroInput;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import com.kowalski.casaapi.crescimento.foto.FotoService;
import com.kowalski.casaapi.crescimento.identidade.DiretorioUsuarios;
import com.kowalski.casaapi.crescimento.medida.Medicao;
import com.kowalski.casaapi.crescimento.medida.MedicaoRepository;
import com.kowalski.casaapi.crescimento.medida.MedicaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class ValidacaoDoRegistroTest {

    static final LocalDate HOJE = LocalDate.of(2026, 11, 23);
    static final LocalDate NASC = LocalDate.of(2026, 5, 1);

    final RegistroRepository registros = mock(RegistroRepository.class);
    final CriancaService criancas = mock(CriancaService.class);
    final MedicaoService medicoes = mock(MedicaoService.class);
    final MedicaoRepository medicaoRepository = mock(MedicaoRepository.class);
    final FotoService fotos = mock(FotoService.class);
    final AcessoFamilia acesso = mock(AcessoFamilia.class);
    final Clock relogio = Clock.fixed(Instant.parse("2026-11-23T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    final RegistroService service = new RegistroService(registros, criancas, medicoes, medicaoRepository, fotos, acesso,
            mock(DiretorioUsuarios.class), relogio);
    final Crianca crianca = new Crianca();

    @BeforeEach
    void preparar() {
        crianca.setId(UUID.randomUUID());
        crianca.setNascimento(NASC);
        when(criancas.carregar(crianca.getId(), false)).thenReturn(crianca);
        when(acesso.usuarioId()).thenReturn(7L);
        when(fotos.doRegistros(anyList())).thenReturn(Map.of());
        when(registros.saveAndFlush(any())).thenAnswer(i -> {
            Registro r = i.getArgument(0);
            if (r.getId() == null) r.setId(UUID.randomUUID());
            return r;
        });
    }

    static RegistroInput registro(LocalDate data, TipoRegistro tipo, String texto) {
        return new RegistroInput(data, tipo, texto, null, null, null, null, null, null, null, null);
    }

    static RegistroInput consulta(LocalDate data, String profissional, LocalDate retorno) {
        return new RegistroInput(data, TipoRegistro.CONSULTA, null, profissional, retorno, null, null, null, null, null, null);
    }

    static RegistroInput album(String chave, String titulo) {
        return new RegistroInput(HOJE, TipoRegistro.MOMENTO, null, null, null, chave, titulo, null, null, null,
                List.of(UUID.randomUUID()));
    }

    private Registro gravado() {
        ArgumentCaptor<Registro> salvo = ArgumentCaptor.forClass(Registro.class);
        verify(registros).saveAndFlush(salvo.capture());
        return salvo.getValue();
    }

    private void recusa(RegistroInput dados, String mensagem) {
        assertThatThrownBy(() -> service.salvar(crianca, null, dados))
                .isInstanceOf(IllegalArgumentException.class).hasMessage(mensagem);
    }

    @Test
    void dadosObrigatorios() {
        recusa(null, "Informe os dados do registro");
        recusa(registro(null, TipoRegistro.MOMENTO, "oi"), "Informe a data");
        recusa(registro(HOJE, null, "oi"), "Informe o tipo do registro");
        verify(registros, never()).saveAndFlush(any());
    }

    @Test
    void dataEntreONascimentoEHoje() {
        recusa(registro(NASC.minusDays(1), TipoRegistro.MOMENTO, "oi"), "A data é anterior ao nascimento");
        recusa(registro(HOJE.plusDays(1), TipoRegistro.MOMENTO, "oi"), "A data não pode ser no futuro");

        service.salvar(crianca, null, registro(NASC, TipoRegistro.MOMENTO, "nasceu"));
        assertThat(gravado().getData()).isEqualTo(NASC);
    }

    @Test
    void textoAte3000CaracteresELimpo() {
        recusa(registro(HOJE, TipoRegistro.MOMENTO, "x".repeat(3001)), "O texto pode ter até 3000 caracteres");

        service.salvar(crianca, null, registro(HOJE, TipoRegistro.MOMENTO, "  sorriu  "));
        Registro r = gravado();
        assertThat(r.getTexto()).isEqualTo("sorriu");
        assertThat(r.getCriancaId()).isEqualTo(crianca.getId());
        assertThat(r.getCriadoPor()).isEqualTo(7L);
    }

    @Test
    void momentoSemTextoESemFotoEhRecusado() {
        recusa(registro(HOJE, TipoRegistro.MOMENTO, "   "), "Escreva algo ou escolha uma foto");
    }

    @Test
    void retornoDaConsultaAteDoisAnosDepois() {
        LocalDate dia = LocalDate.of(2026, 10, 1);
        recusa(consulta(dia, null, dia.minusDays(1)), "O retorno deve ser depois da consulta (até 2 anos)");
        recusa(consulta(dia, null, dia.plusYears(2).plusDays(1)), "O retorno deve ser depois da consulta (até 2 anos)");

        service.salvar(crianca, null, consulta(dia, " Dra. Ana ", dia.plusYears(2)));
        Registro r = gravado();
        assertThat(r.getProximaConsulta()).isEqualTo(dia.plusYears(2));
        assertThat(r.getProfissional()).isEqualTo("Dra. Ana");
    }

    @Test
    void retornoNoMesmoDiaDaConsultaEhAceito() {
        service.salvar(crianca, null, consulta(HOJE, null, HOJE));
        assertThat(gravado().getProximaConsulta()).isEqualTo(HOJE);
    }

    @Test
    void profissionalAte80Caracteres() {
        recusa(consulta(HOJE, "x".repeat(81), null), "O profissional ou local pode ter até 80 caracteres");
    }

    @Test
    void foraDeConsultaProfissionalERetornoSaoIgnorados() {
        service.salvar(crianca, null, new RegistroInput(HOJE, TipoRegistro.MOMENTO, "oi", "Dra. Ana", HOJE.plusDays(30),
                null, null, null, null, null, null));

        Registro r = gravado();
        assertThat(r.getProfissional()).isNull();
        assertThat(r.getProximaConsulta()).isNull();
    }

    @Test
    void mudarORetornoDesfazORetornoRealizado() {
        Registro r = existente(TipoRegistro.CONSULTA);
        r.setProximaConsulta(HOJE.plusDays(30));
        r.setRetornoRealizado(true);

        service.salvar(crianca, r, consulta(HOJE, null, HOJE.plusDays(60)));

        assertThat(r.getProximaConsulta()).isEqualTo(HOJE.plusDays(60));
        assertThat(r.isRetornoRealizado()).isFalse();
        assertThat(r.getAtualizadoEm()).isEqualTo(Instant.parse("2026-11-23T15:00:00Z"));
    }

    @Test
    void manterORetornoMantemORetornoRealizado() {
        Registro r = existente(TipoRegistro.CONSULTA);
        r.setProximaConsulta(HOJE.plusDays(30));
        r.setRetornoRealizado(true);

        service.salvar(crianca, r, consulta(HOJE, "Dra. Ana", HOJE.plusDays(30)));

        assertThat(r.isRetornoRealizado()).isTrue();
    }

    @Test
    void pesagemPrecisaDeUmaMedida() {
        recusa(registro(HOJE, TipoRegistro.PESAGEM, "pesou"), "Informe pelo menos uma medida");
    }

    @Test
    void pesagemLigaAMedicaoGravada() {
        Medicao m = new Medicao();
        m.setId(UUID.randomUUID());
        when(medicoes.gravarDoRegistro(crianca, null, HOJE, 7.5, null, null)).thenReturn(m);

        service.salvar(crianca, null, new RegistroInput(HOJE, TipoRegistro.PESAGEM, null, null, null, null, null, 7.5, null, null, null));

        assertThat(gravado().getMedicaoId()).isEqualTo(m.getId());
    }

    @Test
    void momentoEspecialPrecisaDeNomeAte50Caracteres() {
        recusa(album("especial-praia01", null), "Dê um nome para o momento especial");
        recusa(album("especial-praia01", "  "), "Dê um nome para o momento especial");
        recusa(album("especial-praia01", "x".repeat(51)), "O nome do momento pode ter até 50 caracteres");

        service.salvar(crianca, null, album("especial-praia01", " Primeira praia "));
        Registro r = gravado();
        assertThat(r.getAlbumChave()).isEqualTo("especial-praia01");
        assertThat(r.getAlbumTitulo()).isEqualTo("Primeira praia");
    }

    @Test
    void lugarQueNaoEhEspecialDescartaONome() {
        service.salvar(crianca, null, album(" mes-3 ", "Qualquer nome"));

        Registro r = gravado();
        assertThat(r.getAlbumChave()).isEqualTo("mes-3");
        assertThat(r.getAlbumTitulo()).isNull();
    }

    @Test
    void lugarDoAlbumDesconhecidoEhRecusado() {
        recusa(album("nao-existe", null), "Lugar do álbum desconhecido: nao-existe");
    }

    @Test
    void conflitoNoBancoViraMensagemDeLugarRepetido() {
        doThrow(new DataIntegrityViolationException("uq")).when(registros).saveAndFlush(any());

        recusa(album("mes-3", null), "Este lugar do álbum já tem um registro; altere o existente");
        verify(fotos, never()).definirFotosDoRegistro(any(), any(), any());
    }

    private Registro existente(TipoRegistro tipo) {
        Registro r = new Registro();
        r.setId(UUID.randomUUID());
        r.setCriancaId(crianca.getId());
        r.setData(HOJE);
        r.setTipo(tipo);
        return r;
    }

    private Registro naLinha(LocalDate data, TipoRegistro tipo) {
        Registro r = existente(tipo);
        r.setData(data);
        r.setCriadoEm(data.atStartOfDay(ZoneId.of("America/Sao_Paulo")).toInstant());
        return r;
    }

    private static Medicao medicao(LocalDate data) {
        Medicao m = new Medicao();
        m.setId(UUID.randomUUID());
        m.setData(data);
        m.setPesoKg(7.0);
        m.setCriadoEm(data.atStartOfDay(ZoneId.of("America/Sao_Paulo")).toInstant());
        return m;
    }

    private void naLinhaDoTempo(List<Registro> regs, List<Medicao> meds) {
        when(registros.findByCriancaIdOrderByDataDescCriadoEmDesc(crianca.getId())).thenReturn(regs);
        when(medicaoRepository.findByCriancaIdOrderByDataAscCriadoEmAsc(crianca.getId())).thenReturn(meds);
    }

    @Test
    void paginaETamanhoValidos() {
        assertThatThrownBy(() -> service.linhaDoTempo(crianca.getId(), null, false, -1, 10)).hasMessage("A página começa em 0");
        assertThatThrownBy(() -> service.linhaDoTempo(crianca.getId(), null, false, 0, 0)).hasMessage("O tamanho da página vai de 1 a 100");
        assertThatThrownBy(() -> service.linhaDoTempo(crianca.getId(), null, false, 0, 101)).hasMessage("O tamanho da página vai de 1 a 100");
    }

    @Test
    void linhaDoTempoPaginaDoMaisNovoParaOMaisAntigo() {
        naLinhaDoTempo(List.of(naLinha(LocalDate.of(2026, 9, 1), TipoRegistro.MOMENTO),
                naLinha(LocalDate.of(2026, 11, 1), TipoRegistro.MOMENTO),
                naLinha(LocalDate.of(2026, 10, 1), TipoRegistro.CONSULTA)), List.of());

        LinhaDoTempoResponse p0 = service.linhaDoTempo(crianca.getId(), null, false, 0, 2);
        LinhaDoTempoResponse p1 = service.linhaDoTempo(crianca.getId(), null, false, 1, 2);
        LinhaDoTempoResponse p5 = service.linhaDoTempo(crianca.getId(), null, false, 5, 2);

        assertThat(p0.itens()).extracting(ItemLinhaDoTempo::data).containsExactly(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 10, 1));
        assertThat(p0.total()).isEqualTo(3);
        assertThat(p0.temMais()).isTrue();
        assertThat(p1.itens()).extracting(ItemLinhaDoTempo::data).containsExactly(LocalDate.of(2026, 9, 1));
        assertThat(p1.temMais()).isFalse();
        assertThat(p5.itens()).isEmpty();
        assertThat(p5.temMais()).isFalse();
    }

    @Test
    void medicaoAvulsaEntraNaLinhaEMedicaoDeRegistroNao() {
        Medicao avulsa = medicao(LocalDate.of(2026, 10, 15));
        Medicao doRegistro = medicao(LocalDate.of(2026, 11, 1));
        Registro pesagem = naLinha(LocalDate.of(2026, 11, 1), TipoRegistro.PESAGEM);
        pesagem.setMedicaoId(doRegistro.getId());
        naLinhaDoTempo(List.of(pesagem), List.of(avulsa, doRegistro));

        LinhaDoTempoResponse r = service.linhaDoTempo(crianca.getId(), null, false, 0, 10);

        assertThat(r.itens()).extracting(ItemLinhaDoTempo::origem).containsExactly("REGISTRO", "MEDICAO");
        assertThat(r.itens().get(1).tipo()).isEqualTo(TipoRegistro.PESAGEM);
    }

    @Test
    void filtroPorTipoTiraOsOutrosTiposEAsMedicoes() {
        naLinhaDoTempo(List.of(naLinha(LocalDate.of(2026, 11, 1), TipoRegistro.MOMENTO),
                naLinha(LocalDate.of(2026, 10, 1), TipoRegistro.CONSULTA)), List.of(medicao(LocalDate.of(2026, 10, 15))));

        LinhaDoTempoResponse consultas = service.linhaDoTempo(crianca.getId(), TipoRegistro.CONSULTA, false, 0, 10);
        LinhaDoTempoResponse pesagens = service.linhaDoTempo(crianca.getId(), TipoRegistro.PESAGEM, false, 0, 10);

        assertThat(consultas.itens()).extracting(ItemLinhaDoTempo::tipo).containsExactly(TipoRegistro.CONSULTA);
        assertThat(pesagens.itens()).extracting(ItemLinhaDoTempo::origem).containsExactly("MEDICAO");
    }

    @Test
    void soComFotosMostraSoRegistrosComFoto() {
        Registro comFoto = naLinha(LocalDate.of(2026, 11, 1), TipoRegistro.MOMENTO);
        Registro semFoto = naLinha(LocalDate.of(2026, 10, 1), TipoRegistro.MOMENTO);
        naLinhaDoTempo(List.of(comFoto, semFoto), List.of(medicao(LocalDate.of(2026, 10, 15))));
        when(fotos.doRegistros(anyList())).thenReturn(Map.of(comFoto.getId(),
                List.of(new FotoResponse(UUID.randomUUID(), null, 10, 10, null, null, null, comFoto.getId(), false, null))));

        LinhaDoTempoResponse r = service.linhaDoTempo(crianca.getId(), null, true, 0, 10);

        assertThat(r.itens()).hasSize(1);
        assertThat(r.itens().getFirst().registro().id()).isEqualTo(comFoto.getId());
        assertThat(r.total()).isEqualTo(1);
    }
}
