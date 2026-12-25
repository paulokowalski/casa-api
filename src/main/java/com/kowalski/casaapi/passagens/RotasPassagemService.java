package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.Regra;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RotasPassagemService {

    private final RotaPassagemRepository repository;
    private final Clock relogio;

    @Transactional
    public Map<String, Object> criar(RotaPassagemInput in) {
        RotaConfigurada cfg = ConfiguracaoDaRota.validar(in);
        cfg.exigirDatasFuturas(LocalDate.now(relogio));
        garantirNomeLivre(cfg.nome(), null);
        return repository.buscar(repository.inserir(cfg));
    }

    @Transactional
    public Map<String, Object> atualizar(long id, RotaPassagemInput in) {
        RotaConfigurada atual = configurada(id);
        RotaConfigurada nova = ConfiguracaoDaRota.validar(in);
        nova.exigirDatasNovasNoFuturo(LocalDate.now(relogio), atual);
        garantirNomeLivre(nova.nome(), id);
        repository.atualizar(id, nova);
        if (!nova.buscaOMesmoPrecoQue(atual)) repository.recomecarPrecos(id);
        if (!atual.nome().equals(nova.nome())) {
            repository.renomearHistorico(atual.nome(), nova.nome());
            repository.renomearCompras(id, nova.nome());
        }
        return repository.buscar(id);
    }

    @Transactional
    public Map<String, Object> definirAtiva(long id, boolean ativa) {
        ViagensDaRota viagens = new ViagensDaRota(configurada(id), LocalDate.now(relogio));
        Regra.exigir(!ativa || !viagens.vencida(), "Todas as datas desta rota já passaram: edite as datas");
        repository.definirAtiva(id, ativa);
        return repository.buscar(id);
    }

    @Transactional
    public void remover(long id, boolean historico) {
        String nome = configurada(id).nome();
        repository.remover(id);
        if (historico) repository.apagarHistorico(nome);
    }

    private void garantirNomeLivre(String nome, Long id) {
        Regra.exigir(!repository.existe(nome, id), "Já existe uma rota chamada \"" + nome + "\"");
    }

    private RotaConfigurada configurada(long id) {
        return repository.configurada(id).orElseThrow(() -> new RecursoNaoEncontradoException("Rota " + id + " não encontrada"));
    }
}
