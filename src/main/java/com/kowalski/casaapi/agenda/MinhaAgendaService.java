package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.*;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MinhaAgendaService {

    static final int DIAS_POR_CONSULTA = 400;
    static final int ANOS_A_FRENTE = 5;
    static final int DIAS_POR_PERIODO = 366;

    private final CompromissoRepository compromissos;
    private final FontesDaAgenda fontes;
    private final PessoaService pessoas;
    private final UsuarioLogado usuarioLogado;
    private final Telegram telegram;
    private final Clock relogio;

    @Transactional
    public List<ItemAgenda> itens(LocalDate de, LocalDate ate) {
        if (de == null || ate == null) throw new IllegalArgumentException("Informe o período (de e ate)");
        if (ate.isBefore(de)) throw new IllegalArgumentException("O fim do período vem antes do início");
        if (ChronoUnit.DAYS.between(de, ate) > DIAS_POR_CONSULTA)
            throw new IllegalArgumentException("O período pode ter até " + DIAS_POR_CONSULTA + " dias");
        return itensDa(pessoas.referencia(usuarioLogado.atual().getPessoaId()), de, ate);
    }

    @Transactional
    public List<ItemAgenda> itensDa(Pessoa pessoa, LocalDate de, LocalDate ate) {
        List<ItemAgenda> r = new ArrayList<>(compromissos.queTocamOPeriodo(pessoa.getId(), de, ate).stream()
                .flatMap(c -> c.ocorrenciasEntre(de, ate).stream().map(d -> item(c, d))).toList());
        r.addAll(fontes.automaticos(pessoa, de, ate));
        r.sort(Comparator.comparing(ItemAgenda::data)
                .thenComparing(ItemAgenda::hora, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(ItemAgenda::tipo));
        return r;
    }

    static ItemAgenda item(Compromisso c) {
        return item(c, c.getData());
    }

    static ItemAgenda item(Compromisso c, LocalDate ocorrencia) {
        boolean repete = c.getRepeticao().repete();
        String chave = "compromisso:" + c.getId() + (repete ? ":" + ocorrencia : "");
        return new ItemAgenda(chave, TipoItem.COMPROMISSO, ocorrencia, c.getHora(), c.getTitulo(), c.getObservacao(),
                c.getLocal(), null, !repete && c.isConcluido(), c.getId(), c.getAlerta(), "/agenda", c.getDataFim(),
                c.getRepeticao(), repete ? c.getData() : null, c.getRepetirAte());
    }

    @Transactional(readOnly = true)
    public ItemAgenda buscar(UUID id) {
        return item(meu(id));
    }

    @Transactional
    public ItemAgenda criar(CompromissoInput dados) {
        Compromisso c = Compromisso.novo(usuarioLogado.atual().getPessoaId(), relogio.instant());
        aplicar(c, dados);
        return item(compromissos.save(c));
    }

    @Transactional
    public ItemAgenda atualizar(UUID id, CompromissoInput dados) {
        Compromisso c = meu(id);
        aplicar(c, dados);
        return item(c);
    }

    @Transactional
    public ItemAgenda marcarConcluido(UUID id, boolean concluido) {
        Compromisso c = meu(id);
        if (c.getRepeticao().repete())
            throw new IllegalArgumentException("Um compromisso que se repete não é marcado como feito; ele volta na próxima data");
        c.marcarConcluido(concluido);
        c.alteradoEm(relogio.instant());
        return item(c);
    }

    @Transactional
    public void excluir(UUID id) {
        compromissos.delete(meu(id));
    }

    @Transactional(readOnly = true)
    public ConfiguracaoAgenda configuracao() {
        Pessoa p = pessoas.referencia(usuarioLogado.atual().getPessoaId());
        return new ConfiguracaoAgenda(p.getTelegramChatId(), telegram.disponivel());
    }

    @Transactional
    public ConfiguracaoAgenda salvarConfiguracao(ConfiguracaoInput dados) {
        if (dados == null) throw new IllegalArgumentException("Informe a configuração");
        pessoas.definirTelegram(usuarioLogado.atual().getPessoaId(), dados.telegramChatId());
        return configuracao();
    }

    @Transactional(readOnly = true)
    public void testarTelegram() {
        Pessoa p = pessoas.referencia(usuarioLogado.atual().getPessoaId());
        if (!telegram.disponivel()) throw new IllegalArgumentException("O bot do Telegram não está configurado no servidor");
        if (p.getTelegramChatId() == null) throw new IllegalArgumentException("Informe o id do seu chat no Telegram e salve antes");
        if (!telegram.enviar(p.getTelegramChatId(), "✅ Agenda da casa ligada. Os alertas dos seus compromissos chegam aqui."))
            throw new IllegalArgumentException("O Telegram não aceitou a mensagem. Confira o id e se você já mandou /start para o bot");
    }

    private void aplicar(Compromisso c, CompromissoInput d) {
        if (d == null) throw new IllegalArgumentException("Informe os dados do compromisso");
        String titulo = limpo(d.titulo(), 100, "O título pode ter até 100 caracteres");
        if (titulo == null) throw new IllegalArgumentException("Informe o que é o compromisso");
        if (d.data() == null) throw new IllegalArgumentException("Informe a data");
        if (d.data().isAfter(LocalDate.now(relogio).plusYears(ANOS_A_FRENTE)))
            throw new IllegalArgumentException("A data pode ser até " + ANOS_A_FRENTE + " anos à frente");
        LocalDate dataFim = fimDoPeriodo(d);
        LocalTime hora = dataFim == null ? d.hora() : null;
        boolean alertaComHora = d.alerta() == Alerta.NA_HORA || d.alerta() == Alerta.UMA_HORA_ANTES;
        if (dataFim != null && alertaComHora)
            throw new IllegalArgumentException("Um período não tem hora: escolha o alerta no dia ou na véspera");
        if (hora == null && alertaComHora)
            throw new IllegalArgumentException("Para avisar na hora ou 1 h antes, informe a hora");
        Repeticao repeticao = d.repeticao() == null ? Repeticao.NAO : d.repeticao();
        if (repeticao.repete() && dataFim != null)
            throw new IllegalArgumentException("Um período de vários dias não se repete: marque um dia só");
        if (repeticao.repete() && d.repetirAte() != null && d.repetirAte().isBefore(d.data()))
            throw new IllegalArgumentException("A repetição termina antes da primeira data");
        c.definir(titulo, d.data(), dataFim, hora, limpo(d.local(), 120, "O local pode ter até 120 caracteres"),
                limpo(d.observacao(), 1000, "A observação pode ter até 1000 caracteres"), d.alerta(), repeticao,
                d.repetirAte());
        c.alteradoEm(relogio.instant());
    }

    private static LocalDate fimDoPeriodo(CompromissoInput d) {
        if (d.dataFim() == null || d.dataFim().equals(d.data())) return null;
        if (d.dataFim().isBefore(d.data())) throw new IllegalArgumentException("O último dia vem antes do primeiro");
        if (ChronoUnit.DAYS.between(d.data(), d.dataFim()) >= DIAS_POR_PERIODO)
            throw new IllegalArgumentException("Um período pode ter até " + DIAS_POR_PERIODO + " dias");
        return d.dataFim();
    }

    private Compromisso meu(UUID id) {
        Long pessoaId = usuarioLogado.atual().getPessoaId();
        return compromissos.findById(id).filter(c -> c.ehDe(pessoaId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Compromisso não encontrado"));
    }

    private static String limpo(String s, int max, String mensagem) {
        if (s == null || s.isBlank()) return null;
        String t = s.strip();
        if (t.length() > max) throw new IllegalArgumentException(mensagem);
        return t;
    }
}
