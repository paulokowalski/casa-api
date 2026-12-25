package com.kowalski.casaapi.passagens;

import com.kowalski.casaapi.agenda.AgendaDtos.CompromissoInput;
import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.MinhaAgendaService;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.ServicoIndisponivelException;
import com.kowalski.casaapi.passagens.CompraDePassagemRepository.NovaCompra;
import com.kowalski.casaapi.passagens.Trecho.Par;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ComprasDePassagemService {

    private final CompraDePassagemRepository repository;
    private final RotasPassagemService rotas;
    private final PassagensService painel;
    private final MinhaAgendaService agenda;
    private final UsuarioLogado usuarioLogado;
    private final TransactionOperations transacao;
    private final Clock relogio;

    public List<CompraDePassagem> listar() {
        try {
            return repository.todas(pessoaLogada());
        } catch (DataAccessException e) {
            throw new ServicoIndisponivelException("Passagens compradas indisponíveis (Postgres)", e);
        }
    }

    public CompraGravada registrar(NovaCompraInput in) {
        Instant agora = relogio.instant();
        CompraInput dados = in.compra();
        dados.conferir(diaDe(agora));
        Long id = transacao.execute(_ -> {
            String rota = (String) rotas.definirAtiva(in.rotaId(), false).get("nome");
            Integer media = painel.mediaDoPar(new Par(rota, dados.origem(), dados.destino()), agora).orElse(null);
            return repository.inserir(new NovaCompra(in.rotaId(), rota, dados, media, pessoaLogada(), agora));
        });
        boolean falhouNaAgenda = in.naAgenda() && !gravouNaAgenda(() -> marcar(id, dados.viagem()));
        return new CompraGravada(existente(id), falhouNaAgenda);
    }

    public CompraGravada atualizar(long id, CompraInput dados) {
        CompraDePassagem antes = existente(id);
        Instant quando = antes.compradaEm().toInstant();
        dados.conferir(diaDe(quando));
        Integer media = dados.viagem().mesmoTrecho(antes.viagem()) ? antes.mediaDaEpoca()
                : painel.mediaDoPar(new Par(antes.rota(), dados.origem(), dados.destino()), quando).orElse(null);
        repository.atualizar(id, dados, media);
        boolean agendaDesatualizada = antes.compromissoId() != null && !dados.viagem().equals(antes.viagemNaAgenda());
        boolean falhouNaAgenda = agendaDesatualizada && !gravouNaAgenda(() -> remarcar(antes, dados.viagem()));
        return new CompraGravada(existente(id), falhouNaAgenda);
    }

    public void desfazer(long id, boolean tirarDaAgenda) {
        transacao.executeWithoutResult(_ -> {
            CompraDePassagem compra = existente(id);
            if (tirarDaAgenda && compra.naMinhaAgenda()) agenda.excluir(compra.compromissoId());
            repository.remover(id);
        });
    }

    private void marcar(long id, Viagem viagem) {
        ItemAgenda marcado = agenda.criar(new CompromissoInput(viagem.titulo(), viagem.ida(), null, null, null, null,
                viagem.volta()));
        repository.ligarCompromisso(id, marcado.compromissoId(), viagem);
    }

    private void remarcar(CompraDePassagem compra, Viagem nova) {
        Viagem marcada = compra.viagemNaAgenda();
        ItemAgenda marcado = agenda.buscar(compra.compromissoId());
        boolean mesmasDatas = nova.mesmasDatas(marcada);
        String titulo = marcado.titulo().equals(marcada.titulo()) ? nova.titulo() : marcado.titulo();
        agenda.atualizar(compra.compromissoId(), new CompromissoInput(titulo, mesmasDatas ? marcado.data() : nova.ida(),
                marcado.hora(), marcado.local(), marcado.detalhe(), marcado.alerta(),
                mesmasDatas ? marcado.dataFim() : nova.volta(), marcado.repeticao(), marcado.repetirAte()));
        repository.ligarCompromisso(compra.id(), compra.compromissoId(), nova);
    }

    private boolean gravouNaAgenda(Runnable gravacao) {
        try {
            transacao.executeWithoutResult(_ -> gravacao.run());
            return true;
        } catch (RuntimeException e) {
            log.warn("Compra de passagem gravada sem a Agenda: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    private CompraDePassagem existente(long id) {
        return repository.buscar(id, pessoaLogada())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Compra " + id + " não encontrada"));
    }

    private Long pessoaLogada() {
        return usuarioLogado.atual().getPessoaId();
    }

    private LocalDate diaDe(Instant instante) {
        return instante.atZone(relogio.getZone()).toLocalDate();
    }
}
