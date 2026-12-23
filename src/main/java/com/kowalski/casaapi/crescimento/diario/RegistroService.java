package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.album.CatalogoAlbum;
import com.kowalski.casaapi.crescimento.album.CatalogoAlbum.Lugar;
import com.kowalski.casaapi.crescimento.album.CatalogoAlbum.TipoLugar;
import com.kowalski.casaapi.crescimento.comum.NaoEncontradoException;
import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import com.kowalski.casaapi.crescimento.consulta.ConsultaService;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RegistroService {

    private static final String LUGAR_OCUPADO = "Este lugar do álbum já tem um registro; altere o existente";

    private final RegistroRepository registros;
    private final CriancaService criancas;
    private final MedicaoService medicoes;
    private final MedicaoRepository medicaoRepository;
    private final FotoService fotos;
    private final AcessoFamilia acesso;
    private final Clock relogio;
    private final RespostaDoRegistro respostas;
    private final ConsultaService consultas;

    public RegistroService(RegistroRepository registros, CriancaService criancas, MedicaoService medicoes,
                           MedicaoRepository medicaoRepository, FotoService fotos, AcessoFamilia acesso,
                           DiretorioUsuarios usuarios, Clock relogio, ConsultaService consultas) {
        this.registros = registros;
        this.criancas = criancas;
        this.medicoes = medicoes;
        this.medicaoRepository = medicaoRepository;
        this.fotos = fotos;
        this.acesso = acesso;
        this.relogio = relogio;
        this.consultas = consultas;
        this.respostas = new RespostaDoRegistro(medicoes, medicaoRepository, fotos, usuarios);
    }

    @Transactional(readOnly = true)
    public LinhaDoTempoResponse linhaDoTempo(UUID criancaId, TipoRegistro tipo, boolean soComFotos, int pagina, int tamanho) {
        Crianca c = criancas.carregar(criancaId, false);
        List<Registro> regs = registros.findByCriancaIdOrderByDataDescCriadoEmDesc(criancaId);
        List<Medicao> meds = medicaoRepository.findByCriancaIdOrderByDataAscCriadoEmAsc(criancaId);
        Map<UUID, int[]> ganhos = RegrasDoRegistro.ganhos(meds);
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
        Map<UUID, List<FotoResponse>> fotosDe = soComFotos ? fotos.doRegistros(regs.stream().map(Registro::getId).toList()) : null;
        List<Item> filtrados = soComFotos
                ? todos.stream().filter(i -> !fotosDe.getOrDefault(i.reg().getId(), List.of()).isEmpty()).toList()
                : todos;
        filtrados = filtrados.stream().sorted(Comparator.comparing(Item::data).thenComparing(Item::criadoEm).reversed()).toList();

        int ini = Math.min(filtrados.size(), pagina * tamanho), fim = Math.min(filtrados.size(), ini + tamanho);
        List<Item> pag = filtrados.subList(ini, fim);
        List<Registro> regsPag = pag.stream().map(Item::reg).filter(Objects::nonNull).toList();
        Map<UUID, List<FotoResponse>> fotosPag = fotosDe != null ? fotosDe : fotos.doRegistros(regsPag.stream().map(Registro::getId).toList());
        Map<Long, String> nomes = respostas.nomes(regsPag);
        List<ItemLinhaDoTempo> itens = pag.stream().map(i -> {
            Medicao m = i.reg() != null ? (i.reg().getMedicaoId() == null ? null : medPorId.get(i.reg().getMedicaoId())) : i.med();
            int[] g = m == null ? null : ganhos.get(m.getId());
            RegistroResponse rr = i.reg() == null ? null : respostas.resposta(c, i.reg(), m, fotosPag.getOrDefault(i.reg().getId(), List.of()), nomes);
            return new ItemLinhaDoTempo(i.reg() != null ? "REGISTRO" : "MEDICAO", i.reg() != null ? i.reg().getTipo() : TipoRegistro.PESAGEM,
                    i.data(), Idade.dias(c.getNascimento(), i.data()), Idade.texto(c.getNascimento(), i.data()), RegrasDoRegistro.mesDeVida(c, i.data()),
                    rr, i.reg() == null ? medicoes.resposta(c, m) : null, g == null ? null : g[0], g == null ? null : g[1]);
        }).toList();
        return new LinhaDoTempoResponse(itens, pagina, tamanho, filtrados.size(), fim < filtrados.size());
    }

    @Transactional(readOnly = true)
    public RegistroResponse buscar(UUID criancaId, UUID id) {
        Crianca c = criancas.carregar(criancaId, false);
        return respostas.resposta(c, daCrianca(criancaId, id));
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
        RegrasDoRegistro.exigirFotosOuMedidas(d, conteudo, fotoIds);
        Instant agora = relogio.instant();
        Registro r = existente != null ? existente : Registro.novo(c.getId(), acesso.usuarioId(), agora);
        LocalDate retornoAnterior = r.getProximaConsulta();
        boolean deixouDeSerConsulta = r.getTipo() == TipoRegistro.CONSULTA && d.tipo() != TipoRegistro.CONSULTA;
        UUID medicaoId = medicoes.gravarDoRegistro(c, r.getMedicaoId(), d.data(), d.pesoKg(), d.comprimentoCm(), d.perimetroCm())
                .map(Medicao::getId).orElse(null);
        r.descrever(conteudo, medicaoId, agora);
        r = gravar(r);
        fotos.definirFotosDoRegistro(c, r.getId(), fotoIds);
        if (deixouDeSerConsulta) consultas.reabrirDo(r.getId());
        acompanharConsultas(r, d.consultaMarcadaId(), retornoAnterior);
        return respostas.resposta(c, r);
    }

    private void acompanharConsultas(Registro r, UUID consultaMarcadaId, LocalDate retornoAnterior) {
        if (r.getTipo() == TipoRegistro.CONSULTA && consultaMarcadaId != null)
            consultas.realizar(r.getCriancaId(), consultaMarcadaId, r.getId());
        if (!Objects.equals(retornoAnterior, r.getProximaConsulta()))
            consultas.definirRetorno(r.getCriancaId(), r.getId(), r.getProximaConsulta(), r.getProfissional());
    }

    private ConteudoDoRegistro conteudo(Crianca c, Registro existente, RegistroInput d) {
        LocalDate retorno = RegrasDoRegistro.retornoValidado(c, d);
        boolean consulta = d.tipo() == TipoRegistro.CONSULTA;
        String chave = d.albumChave() == null || d.albumChave().isBlank() ? null : d.albumChave().trim();
        String titulo = chave == null ? null : tituloDoLugar(c, existente, chave, RegrasDoRegistro.vazioViraNulo(d.albumTitulo()));
        return new ConteudoDoRegistro(d.data(), d.tipo(), RegrasDoRegistro.vazioViraNulo(d.texto()),
                consulta ? RegrasDoRegistro.vazioViraNulo(d.profissional()) : null, retorno, chave, titulo);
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

    private Registro gravar(Registro r) {
        try {
            return registros.saveAndFlush(r);
        } catch (DataIntegrityViolationException _) {
            throw new RegraDeNegocioException(LUGAR_OCUPADO);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Registro> doAlbum(UUID criancaId) {
        return registros.findByCriancaIdAndAlbumChaveNotNull(criancaId).stream()
                .sorted(Comparator.comparing(Registro::getData))
                .collect(Collectors.toMap(Registro::getAlbumChave, x -> x, (_, depois) -> depois, LinkedHashMap::new));
    }

    private Registro daCrianca(UUID criancaId, UUID id) {
        return registros.findById(id).filter(r -> r.getCriancaId().equals(criancaId))
                .orElseThrow(() -> new NaoEncontradoException("Registro não encontrado"));
    }

}
