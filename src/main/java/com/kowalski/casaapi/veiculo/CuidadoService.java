package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.veiculo.CuidadoDtos.Acompanhamento;
import com.kowalski.casaapi.veiculo.CuidadoDtos.ConclusaoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoDoCarro;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoResponse;
import com.kowalski.casaapi.veiculo.CuidadoDtos.FeitoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.FeitoResponse;
import com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

@Service
@RequiredArgsConstructor
public class CuidadoService {

    private static final int DIAS_DO_MES = 30;
    private static final Comparator<CuidadoResponse> PELO_QUE_VENCE_ANTES = Comparator
            .comparing(CuidadoService::quandoVence, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(CuidadoResponse::titulo);

    private final VeiculoRepository veiculos;
    private final CuidadoRepository cuidados;
    private final RegistroDeQuilometragemRepository registros;
    private final CuidadoFeitoRepository feitos;
    private final Clock relogio;

    @Transactional(readOnly = true)
    Map<UUID, Acompanhamento> dos(Collection<UUID> carros) {
        var quilometragens = quilometragensDos(carros);
        var todos = cuidados.findAllByVeiculoIdIn(carros);
        var porCarro = todos.stream().collect(groupingBy(Cuidado::getVeiculoId));
        var porCuidado = feitos.findAllByCuidadoIdInOrderByDataDescCriadoEmDesc(todos.stream().map(Cuidado::getId).toList())
                .stream().collect(groupingBy(CuidadoFeito::getCuidadoId, mapping(FeitoResponse::de, toList())));
        return carros.stream().collect(toMap(Function.identity(),
                carro -> acompanhamento(porCarro.getOrDefault(carro, List.of()), quilometragens.get(carro), porCuidado)));
    }

    @Transactional(readOnly = true)
    public List<CuidadoDoCarro> emAberto() {
        var nomes = veiculos.findAll().stream().collect(toMap(Veiculo::getId, Veiculo::getApelido));
        var quilometragens = quilometragensDos(nomes.keySet());
        return cuidados.findAll().stream()
                .filter(c -> c.getProximaData() != null || c.getProximaKm() != null)
                .map(c -> new CuidadoDoCarro(c.getId(), nomes.get(c.getVeiculoId()), c.titulo(), c.getProximaData(),
                        c.getProximaKm(), c.situacaoPorKm(hoje(),quilometragens.get(c.getVeiculoId()))))
                .toList();
    }

    @Transactional
    public void adicionar(UUID veiculoId, CuidadoInput dados) {
        exigirCarro(veiculoId);
        cuidados.save(Cuidado.novo(veiculoId, dados, Instant.now(relogio)));
    }

    @Transactional
    public void alterar(UUID veiculoId, UUID cuidadoId, CuidadoInput dados) {
        buscar(veiculoId, cuidadoId).alterar(dados, Instant.now(relogio));
    }

    @Transactional
    public void concluir(UUID veiculoId, UUID cuidadoId, ConclusaoInput conclusao) {
        var agora = Instant.now(relogio);
        buscar(veiculoId, cuidadoId).concluir(conclusao, hoje(), quilometragemDo(veiculoId), agora);
        feitos.save(CuidadoFeito.novo(cuidadoId, conclusao.feito(hoje()), agora));
    }

    @Transactional
    public void remover(UUID veiculoId, UUID cuidadoId) {
        cuidados.delete(buscar(veiculoId, cuidadoId));
    }

    @Transactional
    public void adicionarFeito(UUID veiculoId, UUID cuidadoId, FeitoInput dados) {
        buscar(veiculoId, cuidadoId);
        feitos.save(CuidadoFeito.novo(cuidadoId, dados, Instant.now(relogio)));
    }

    @Transactional
    public void alterarFeito(UUID veiculoId, UUID cuidadoId, UUID feitoId, FeitoInput dados) {
        buscarFeito(veiculoId, cuidadoId, feitoId).alterar(dados);
    }

    @Transactional
    public void removerFeito(UUID veiculoId, UUID cuidadoId, UUID feitoId) {
        feitos.delete(buscarFeito(veiculoId, cuidadoId, feitoId));
    }

    @Transactional(readOnly = true)
    Quilometragem quilometragemDo(UUID veiculoId) {
        return quilometragensDos(List.of(veiculoId)).get(veiculoId);
    }

    @Transactional
    public void registrarQuilometragem(UUID veiculoId, int km) {
        exigirCarro(veiculoId);
        quilometragemDo(veiculoId).exigirQueAvance(km);
        registros.save(RegistroDeQuilometragem.novo(veiculoId, hoje(), km, Instant.now(relogio)));
    }

    @Transactional
    public void apagarQuilometragem(UUID veiculoId, UUID registroId) {
        var quilometragem = quilometragemDo(veiculoId);
        var registro = quilometragem.registros().stream().filter(r -> registroId.equals(r.getId())).findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Quilometragem " + registroId + " não encontrada"));
        Regra.exigir(registro.equals(quilometragem.registros().getLast()),
                "Só a última quilometragem registrada pode ser apagada");
        registros.delete(registro);
    }

    private Acompanhamento acompanhamento(List<Cuidado> doCarro, Quilometragem quilometragem,
                                          Map<UUID, List<FeitoResponse>> porCuidado) {
        return new Acompanhamento(quilometragem.ultimo().map(ultimo -> resposta(ultimo, quilometragem)).orElse(null),
                doCarro.stream().map(c -> resposta(c, quilometragem, porCuidado.getOrDefault(c.getId(), List.of())))
                        .sorted(PELO_QUE_VENCE_ANTES).toList());
    }

    private static QuilometragemResponse resposta(RegistroDeQuilometragem ultimo, Quilometragem quilometragem) {
        var porMes = quilometragem.kmPorDia().map(porDia -> (int) Math.round(porDia * DIAS_DO_MES)).orElse(null);
        return new QuilometragemResponse(ultimo.getId(), ultimo.getKm(), ultimo.getData(), porMes);
    }

    private CuidadoResponse resposta(Cuidado c, Quilometragem quilometragem, List<FeitoResponse> doCuidado) {
        var feitoEm = doCuidado.isEmpty() ? null : doCuidado.getFirst().data();
        var previsao = c.getProximaKm() == null ? null : quilometragem.previsaoDe(c.getProximaKm()).orElse(null);
        return new CuidadoResponse(c.getId(), c.getTipo(), c.getNome(), c.titulo(), c.getProximaData(), c.getProximaKm(),
                previsao, feitoEm, c.situacao(hoje(), quilometragem), doCuidado);
    }

    private static LocalDate quandoVence(CuidadoResponse cuidado) {
        return Stream.of(cuidado.proximaData(), cuidado.previsaoPorKm())
                .filter(data -> data != null).min(Comparator.naturalOrder()).orElse(null);
    }

    private Map<UUID, Quilometragem> quilometragensDos(Collection<UUID> carros) {
        var porCarro = registros.findAllByVeiculoIdInOrderByCriadoEmAsc(carros).stream()
                .collect(groupingBy(RegistroDeQuilometragem::getVeiculoId));
        return carros.stream().collect(toMap(Function.identity(),
                carro -> new Quilometragem(porCarro.getOrDefault(carro, List.of()))));
    }

    private Cuidado buscar(UUID veiculoId, UUID cuidadoId) {
        return cuidados.findByIdAndVeiculoId(cuidadoId, veiculoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cuidado " + cuidadoId + " não encontrado"));
    }

    private CuidadoFeito buscarFeito(UUID veiculoId, UUID cuidadoId, UUID feitoId) {
        buscar(veiculoId, cuidadoId);
        return feitos.findByIdAndCuidadoId(feitoId, cuidadoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Registro " + feitoId + " não encontrado"));
    }

    private void exigirCarro(UUID id) {
        if (!veiculos.existsById(id)) throw new RecursoNaoEncontradoException("Carro " + id + " não encontrado");
    }

    private LocalDate hoje() {
        return LocalDate.now(relogio);
    }
}
