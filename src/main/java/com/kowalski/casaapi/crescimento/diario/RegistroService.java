package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.album.CatalogoAlbum;
import com.kowalski.casaapi.crescimento.album.CatalogoAlbum.Lugar;
import com.kowalski.casaapi.crescimento.album.CatalogoAlbum.TipoLugar;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.crianca.Crianca;
import com.kowalski.casaapi.crescimento.crianca.CriancaService;
import com.kowalski.casaapi.crescimento.crianca.Idade;
import com.kowalski.casaapi.crescimento.diario.RegistroDtos.*;
import com.kowalski.casaapi.crescimento.familia.AcessoFamilia;
import com.kowalski.casaapi.crescimento.foto.FotoDtos.FotoResponse;
import com.kowalski.casaapi.crescimento.foto.FotoService;
import com.kowalski.casaapi.crescimento.identidade.DiretorioUsuarios;
import com.kowalski.casaapi.crescimento.medida.Medicao;
import com.kowalski.casaapi.crescimento.medida.MedicaoRepository;
import com.kowalski.casaapi.crescimento.medida.MedicaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RegistroService {

    private static final String LUGAR_OCUPADO = "Este lugar do álbum já tem um registro; altere o existente";

    private final RegistroRepository registros;
    private final CriancaService criancas;
    private final MedicaoService medicoes;
    private final MedicaoRepository medicaoRepository;
    private final FotoService fotos;
    private final AcessoFamilia acesso;
    private final DiretorioUsuarios usuarios;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public LinhaDoTempoResponse linhaDoTempo(UUID criancaId, TipoRegistro tipo, boolean soComFotos, int pagina, int tamanho) {
        Crianca c = criancas.carregar(criancaId, false);
        List<Registro> regs = registros.findByCriancaIdOrderByDataDescCriadoEmDesc(criancaId);
        List<Medicao> meds = medicaoRepository.findByCriancaIdOrderByDataAscCriadoEmAsc(criancaId);
        Map<UUID, int[]> ganhos = ganhos(meds);
        Map<UUID, Medicao> medPorId = meds.stream().collect(Collectors.toMap(Medicao::getId, m -> m));
        Set<UUID> ligadas = regs.stream().map(Registro::getMedicaoId).filter(Objects::nonNull).collect(Collectors.toSet());

        record Item(LocalDate data, Instant criadoEm, Registro reg, Medicao med) {
        }
        List<Item> todos = new ArrayList<>();
        regs.stream().filter(r -> tipo == null || r.getTipo() == tipo)
                .forEach(r -> todos.add(new Item(r.getData(), r.getCriadoEm(), r, null)));
        if (!soComFotos && (tipo == null || tipo == TipoRegistro.PESAGEM))
            meds.stream().filter(m -> !ligadas.contains(m.getId()))
                    .forEach(m -> todos.add(new Item(m.getData(), m.getCriadoEm(), null, m)));
        Map<UUID, List<FotoResponse>> fotosDe;
        List<Item> filtrados = todos;
        if (soComFotos) {
            fotosDe = fotos.doRegistros(regs.stream().map(Registro::getId).toList());
            filtrados = todos.stream().filter(i -> !fotosDe.getOrDefault(i.reg().getId(), List.of()).isEmpty()).toList();
        } else {
            fotosDe = null;
        }
        filtrados = filtrados.stream().sorted(Comparator.comparing(Item::data).thenComparing(Item::criadoEm).reversed()).toList();

        int ini = Math.min(filtrados.size(), pagina * tamanho), fim = Math.min(filtrados.size(), ini + tamanho);
        List<Item> pag = filtrados.subList(ini, fim);
        List<Registro> regsPag = pag.stream().map(Item::reg).filter(Objects::nonNull).toList();
        Map<UUID, List<FotoResponse>> fotosPag = fotosDe != null ? fotosDe : fotos.doRegistros(regsPag.stream().map(Registro::getId).toList());
        Map<Long, String> nomes = nomes(regsPag);
        List<ItemLinhaDoTempo> itens = pag.stream().map(i -> {
            Medicao m = i.reg() != null ? (i.reg().getMedicaoId() == null ? null : medPorId.get(i.reg().getMedicaoId())) : i.med();
            int[] g = m == null ? null : ganhos.get(m.getId());
            RegistroResponse rr = i.reg() == null ? null : resposta(c, i.reg(), m, fotosPag.getOrDefault(i.reg().getId(), List.of()), nomes);
            return new ItemLinhaDoTempo(i.reg() != null ? "REGISTRO" : "MEDICAO", i.reg() != null ? i.reg().getTipo() : TipoRegistro.PESAGEM,
                    i.data(), Idade.dias(c.getNascimento(), i.data()), Idade.texto(c.getNascimento(), i.data()), mesDeVida(c, i.data()),
                    rr, i.reg() == null ? medicoes.resposta(c, m) : null, g == null ? null : g[0], g == null ? null : g[1]);
        }).toList();
        return new LinhaDoTempoResponse(itens, pagina, tamanho, filtrados.size(), fim < filtrados.size());
    }

    @Transactional(readOnly = true)
    public RegistroResponse buscar(UUID criancaId, UUID id) {
        Crianca c = criancas.carregar(criancaId, false);
        return resposta(c, daCrianca(criancaId, id));
    }

    @Transactional
    public RegistroResponse criar(UUID criancaId, RegistroInput dados) {
        Crianca c = criancas.carregar(criancaId, true);
        return salvar(c, null, dados);
    }

    @Transactional
    public RegistroResponse atualizar(UUID criancaId, UUID id, RegistroInput dados) {
        Crianca c = criancas.carregar(criancaId, true);
        return salvar(c, daCrianca(criancaId, id), dados);
    }

    @Transactional
    public void marcarRetornoRealizado(UUID criancaId, LocalDate data) {
        criancas.carregar(criancaId, true);
        List<Registro> marcados = registros.findByCriancaIdAndProximaConsultaAndRetornoRealizadoFalse(criancaId, data);
        if (marcados.isEmpty()) throw new NaoEncontradoException("Nenhum retorno pendente marcado para esta data");
        marcados.forEach(Registro::marcarRetornoRealizado);
    }

    @Transactional
    public void excluir(UUID criancaId, UUID id) {
        Crianca c = criancas.carregar(criancaId, true);
        excluir(c, daCrianca(criancaId, id));
    }

    @Transactional
    public void excluir(Crianca c, Registro r) {
        fotos.excluirDoRegistro(c, r.getId());
        UUID medicaoId = r.getMedicaoId();
        registros.delete(r);
        registros.flush();
        medicoes.excluirDoRegistro(medicaoId);
    }

    @Transactional
    public RegistroResponse salvar(Crianca c, Registro existente, RegistroInput d) {
        ConteudoDoRegistro conteudo = conteudo(c, existente, d);
        List<UUID> fotoIds = fotosEscolhidas(existente, d);
        exigirFotosOuMedidas(d, conteudo, fotoIds);
        Instant agora = relogio.instant();
        Registro r = existente != null ? existente : Registro.novo(c.getId(), acesso.usuarioId(), agora);
        UUID medicaoId = medicoes.gravarDoRegistro(c, r.getMedicaoId(), d.data(), d.pesoKg(), d.comprimentoCm(), d.perimetroCm())
                .map(Medicao::getId).orElse(null);
        r.descrever(conteudo, medicaoId, agora);
        r = gravar(r);
        fotos.definirFotosDoRegistro(c, r.getId(), fotoIds);
        return resposta(c, r);
    }

    private ConteudoDoRegistro conteudo(Crianca c, Registro existente, RegistroInput d) {
        if (d.data().isBefore(c.getNascimento())) throw new RegraDeNegocioException("A data é anterior ao nascimento");
        boolean consulta = d.tipo() == TipoRegistro.CONSULTA;
        LocalDate retorno = consulta ? d.proximaConsulta() : null;
        if (retorno != null && (retorno.isBefore(d.data()) || retorno.isAfter(d.data().plusYears(2))))
            throw new RegraDeNegocioException("O retorno deve ser depois da consulta (até 2 anos)");
        String chave = d.albumChave() == null || d.albumChave().isBlank() ? null : d.albumChave().trim();
        String titulo = chave == null ? null : tituloDoLugar(c, existente, chave, vazioViraNulo(d.albumTitulo()));
        return new ConteudoDoRegistro(d.data(), d.tipo(), vazioViraNulo(d.texto()),
                consulta ? vazioViraNulo(d.profissional()) : null, retorno, chave, titulo);
    }

    private String tituloDoLugar(Crianca c, Registro existente, String chave, String tituloEspecial) {
        Lugar lugar = CatalogoAlbum.lugar(chave, tituloEspecial)
                .orElseThrow(() -> new RegraDeNegocioException("Lugar do álbum desconhecido: " + chave));
        boolean especial = lugar.tipo() == TipoLugar.ESPECIAL;
        if (especial && tituloEspecial == null) throw new RegraDeNegocioException("Dê um nome para o momento especial");
        registros.findByCriancaIdAndAlbumChave(c.getId(), chave)
                .filter(outro -> existente == null || !outro.getId().equals(existente.getId()))
                .ifPresent(_ -> {
                    throw new RegraDeNegocioException(LUGAR_OCUPADO);
                });
        return especial ? tituloEspecial : null;
    }

    private List<UUID> fotosEscolhidas(Registro existente, RegistroInput d) {
        if (d.fotoIds() != null) return d.fotoIds();
        if (existente == null) return List.of();
        return fotos.doRegistros(List.of(existente.getId())).getOrDefault(existente.getId(), List.of()).stream()
                .map(FotoResponse::id).toList();
    }

    private static void exigirFotosOuMedidas(RegistroInput d, ConteudoDoRegistro conteudo, List<UUID> fotoIds) {
        boolean temMedida = d.pesoKg() != null || d.comprimentoCm() != null || d.perimetroCm() != null;
        if (conteudo.albumChave() != null && fotoIds.isEmpty())
            throw new RegraDeNegocioException("Escolha pelo menos uma foto para o álbum");
        if (d.tipo() == TipoRegistro.PESAGEM && !temMedida) throw new RegraDeNegocioException("Informe pelo menos uma medida");
        if (d.tipo() == TipoRegistro.MOMENTO && conteudo.texto() == null && fotoIds.isEmpty())
            throw new RegraDeNegocioException("Escreva algo ou escolha uma foto");
    }

    private Registro gravar(Registro r) {
        try {
            return registros.saveAndFlush(r);
        } catch (DataIntegrityViolationException _) {
            throw new RegraDeNegocioException(LUGAR_OCUPADO);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Registro> doAlbum(UUID criancaId) {
        Map<String, Registro> r = new LinkedHashMap<>();
        registros.findByCriancaIdAndAlbumChaveNotNull(criancaId).stream()
                .sorted(Comparator.comparing(Registro::getData)).forEach(x -> r.put(x.getAlbumChave(), x));
        return r;
    }

    private RegistroResponse resposta(Crianca c, Registro r) {
        Medicao m = r.getMedicaoId() == null ? null : medicaoRepository.findById(r.getMedicaoId()).orElse(null);
        return resposta(c, r, m, fotos.doRegistros(List.of(r.getId())).getOrDefault(r.getId(), List.of()), nomes(List.of(r)));
    }

    private RegistroResponse resposta(Crianca c, Registro r, Medicao m, List<FotoResponse> fs, Map<Long, String> nomes) {
        AlbumRef album = r.getAlbumChave() == null ? null : CatalogoAlbum.lugar(r.getAlbumChave(), r.getAlbumTitulo())
                .map(l -> new AlbumRef(l.chave(), l.titulo(), CatalogoAlbum.rotulo(l))).orElse(null);
        return new RegistroResponse(r.getId(), r.getCriancaId(), r.getData(), Idade.dias(c.getNascimento(), r.getData()),
                Idade.texto(c.getNascimento(), r.getData()), mesDeVida(c, r.getData()), r.getTipo(), r.getTexto(), r.getProfissional(),
                r.getProximaConsulta(), album, m == null ? null : medicoes.resposta(c, m), fs, r.getCriadoPor(),
                r.getCriadoPor() == null ? null : nomes.get(r.getCriadoPor()), r.getCriadoEm(), r.getAtualizadoEm());
    }

    private Map<Long, String> nomes(List<Registro> regs) {
        Set<Long> ids = regs.stream().map(Registro::getCriadoPor).filter(Objects::nonNull).collect(Collectors.toSet());
        return ids.isEmpty() ? Map.of() : usuarios.nomes(ids);
    }

    static Map<UUID, int[]> ganhos(List<Medicao> meds) {
        Map<UUID, int[]> r = new HashMap<>();
        Medicao ant = null;
        for (Medicao m : meds.stream().filter(x -> x.getPesoKg() != null).sorted(Comparator.comparing(Medicao::getData)).toList()) {
            if (ant != null) r.put(m.getId(), new int[]{(int) Math.round((m.getPesoKg() - ant.getPesoKg()) * 1000), Idade.dias(ant.getData(), m.getData())});
            ant = m;
        }
        return r;
    }

    static int mesDeVida(Crianca c, LocalDate data) {
        return Idade.mesesCompletos(c.getNascimento(), data);
    }

    private Registro daCrianca(UUID criancaId, UUID id) {
        return registros.findById(id).filter(r -> r.getCriancaId().equals(criancaId))
                .orElseThrow(() -> new NaoEncontradoException("Registro não encontrado"));
    }

    private static String vazioViraNulo(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
