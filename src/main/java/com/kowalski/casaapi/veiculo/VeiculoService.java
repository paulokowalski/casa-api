package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.carro.CarroService;
import com.kowalski.casaapi.carro.ValorRegistrado;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.veiculo.VeiculoDtos.ConsultaFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.FichaTecnica;
import com.kowalski.casaapi.veiculo.VeiculoDtos.OpcaoFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.PontoFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoInput;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VeiculoService {

    private final VeiculoRepository veiculos;
    private final CarroService carros;
    private final TabelaFipe tabelaFipe;
    private final CuidadoService cuidados;
    private final Clock relogio;

    @Transactional(readOnly = true)
    public List<VeiculoResponse> listar() {
        var lista = veiculos.findAllByOrderByApelidoAsc();
        var registrados = carros.historicoDos(lista.stream().map(Veiculo::getCodigoFipe).toList());
        var acompanhamentos = cuidados.dos(lista.stream().map(Veiculo::getId).toList());
        return lista.stream()
                .map(v -> VeiculoResponse.de(v, historicoDo(v, registrados), acompanhamentos.get(v.getId()))).toList();
    }

    public VeiculoResponse criar(VeiculoInput dados) {
        garantirCodigoLivre(dados.codigoFipe(), null);
        var fipe = tabelaFipe.consultar(dados.codigoFipe(), dados.anoModelo());
        var veiculo = salvar(Veiculo.novo(dados, fipe, Instant.now(relogio)));
        carros.registrar(fipe.paraHistorico());
        quilometragemInformada(dados).ifPresent(km -> cuidados.registrarQuilometragem(veiculo.getId(), km));
        return resposta(veiculo);
    }

    public VeiculoResponse atualizar(UUID id, VeiculoInput dados) {
        var veiculo = buscar(id);
        garantirCodigoLivre(dados.codigoFipe(), id);
        var quilometragem = cuidados.quilometragemDo(id);
        var kmNova = quilometragemInformada(dados)
                .filter(km -> quilometragem.ultimo().filter(ultimo -> ultimo.getKm() == km).isEmpty());
        kmNova.ifPresent(quilometragem::exigirQueAvance);
        ConsultaFipe fipe = veiculo.mudaIdentificacao(dados)
                ? tabelaFipe.consultar(dados.codigoFipe(), dados.anoModelo())
                : null;
        if (fipe != null) veiculo.identificar(fipe);
        veiculo.atualizar(dados, Instant.now(relogio));
        var salvo = salvar(veiculo);
        if (fipe != null) carros.registrar(fipe.paraHistorico());
        kmNova.ifPresent(km -> cuidados.registrarQuilometragem(id, km));
        return resposta(salvo);
    }

    @Transactional
    public void remover(UUID id) {
        veiculos.delete(buscar(id));
    }

    public List<OpcaoFipe> marcas() {
        return tabelaFipe.marcas();
    }

    public List<OpcaoFipe> modelos(String marca) {
        return tabelaFipe.modelos(marca);
    }

    public List<OpcaoFipe> anos(String marca, String modelo) {
        return tabelaFipe.anos(marca, modelo);
    }

    public List<OpcaoFipe> anosDoCodigo(String codigoFipe) {
        return tabelaFipe.anosDoCodigo(codigoFipe);
    }

    public ConsultaFipe consultar(String codigoFipe, String anoModelo) {
        return tabelaFipe.consultar(codigoFipe, anoModelo);
    }

    public ConsultaFipe consultarModelo(String marca, String modelo, String anoModelo) {
        return tabelaFipe.consultarModelo(marca, modelo, anoModelo);
    }

    @Scheduled(cron = "${fipe.coleta-cron:0 10 7 * * *}", zone = "America/Sao_Paulo")
    public void coletar() {
        for (var veiculo : veiculos.findAll()) {
            try {
                var fipe = tabelaFipe.consultar(veiculo.getCodigoFipe(), veiculo.getAnoModelo());
                if (carros.registrar(fipe.paraHistorico())) {
                    log.info("FIPE: valor de {} registrado para {}", fipe.mesReferencia(), veiculo.getCodigoFipe());
                }
            } catch (RuntimeException e) {
                log.warn("FIPE: não foi possível coletar {}: {}", veiculo.getCodigoFipe(), e.getMessage());
            }
        }
    }

    private static Optional<Integer> quilometragemInformada(VeiculoInput dados) {
        return Optional.ofNullable(dados.ficha()).map(FichaTecnica::quilometragem);
    }

    private VeiculoResponse resposta(Veiculo veiculo) {
        return VeiculoResponse.de(veiculo, historicoDo(veiculo, carros.historicoDos(List.of(veiculo.getCodigoFipe()))),
                cuidados.dos(List.of(veiculo.getId())).get(veiculo.getId()));
    }

    private static List<PontoFipe> historicoDo(Veiculo veiculo, List<ValorRegistrado> registrados) {
        return registrados.stream()
                .filter(r -> r.doCarro(veiculo.getCodigoFipe(), veiculo.getAnoModelo(), veiculo.getAno()))
                .map(r -> new PontoFipe(r.mesReferencia(), r.valor()))
                .toList();
    }

    private Veiculo buscar(UUID id) {
        return veiculos.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Carro " + id + " não encontrado"));
    }

    private Veiculo salvar(Veiculo veiculo) {
        try {
            return veiculos.saveAndFlush(veiculo);
        } catch (DataIntegrityViolationException e) {
            throw new RegraDeNegocioException("Esse carro (código FIPE " + veiculo.getCodigoFipe() + ") já está cadastrado", e);
        }
    }

    private void garantirCodigoLivre(String codigoFipe, UUID id) {
        boolean emUso = id == null ? veiculos.existsByCodigoFipe(codigoFipe) : veiculos.existsByCodigoFipeAndIdNot(codigoFipe, id);
        if (emUso) {
            throw new RegraDeNegocioException("Esse carro (código FIPE " + codigoFipe + ") já está cadastrado");
        }
    }
}
