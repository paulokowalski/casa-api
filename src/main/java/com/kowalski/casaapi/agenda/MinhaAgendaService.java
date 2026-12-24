package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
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
        if (ate.isBefore(de)) throw new RegraDeNegocioException("O fim do período vem antes do início");
        if (ChronoUnit.DAYS.between(de, ate) > DIAS_POR_CONSULTA)
            throw new RegraDeNegocioException("O período pode ter até " + DIAS_POR_CONSULTA + " dias");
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

    private ItemAgenda item(Compromisso c) {
        return item(c, c.getData());
    }

    private ItemAgenda item(Compromisso c, LocalDate ocorrencia) {
        boolean repete = c.getRepeticao().repete();
        String chave = "compromisso:" + c.getId() + (repete ? ":" + ocorrencia : "");
        return new ItemAgenda(chave, TipoItem.COMPROMISSO, ocorrencia, c.getHora(), c.getTitulo(), c.getObservacao(),
                c.getLocal(), null, !repete && c.isConcluido(), c.getId(), c.getAlerta(), "/agenda", c.getDataFim(),
                c.getRepeticao(), repete ? c.getData() : null, c.getRepetirAte(),
                LocalDateTime.ofInstant(c.getAtualizadoEm(), relogio.getZone()));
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
            throw new RegraDeNegocioException("Um compromisso que se repete não é marcado como feito; ele volta na próxima data");
        c.marcarConcluido(concluido);
        c.alteradoEm(relogio.instant());
        return item(c);
    }

    @Transactional
    public void excluir(UUID id) {
        compromissos.delete(meu(id));
    }

    @Transactional
    public void pularData(UUID id, LocalDate data) {
        Compromisso c = meu(id);
        c.pular(data);
        if (c.todasAsDatasPuladas()) compromissos.delete(c);
    }

    @Transactional(readOnly = true)
    public ConfiguracaoAgenda configuracao() {
        Pessoa p = pessoas.referencia(usuarioLogado.atual().getPessoaId());
        return new ConfiguracaoAgenda(p.getTelegramChatId(), telegram.disponivel());
    }

    @Transactional
    public ConfiguracaoAgenda salvarConfiguracao(ConfiguracaoInput dados) {
        pessoas.definirTelegram(usuarioLogado.atual().getPessoaId(), dados.telegramChatId());
        return configuracao();
    }

    @Transactional(readOnly = true)
    public void testarTelegram() {
        Pessoa p = pessoas.referencia(usuarioLogado.atual().getPessoaId());
        if (!telegram.disponivel()) throw new RegraDeNegocioException("O bot do Telegram não está configurado no servidor");
        if (p.getTelegramChatId() == null) throw new RegraDeNegocioException("Informe o id do seu chat no Telegram e salve antes");
        if (!telegram.enviar(p.getTelegramChatId(), "✅ Agenda da casa ligada. Os alertas dos seus compromissos chegam aqui."))
            throw new RegraDeNegocioException("O Telegram não aceitou a mensagem. Confira o id e se você já mandou /start para o bot");
    }

    private void aplicar(Compromisso c, CompromissoInput d) {
        if (d.data().isAfter(LocalDate.now(relogio).plusYears(ANOS_A_FRENTE)))
            throw new RegraDeNegocioException("A data pode ser até " + ANOS_A_FRENTE + " anos à frente");
        LocalDate dataFim = fimDoPeriodo(d).orElse(null);
        LocalTime hora = dataFim == null ? d.hora() : null;
        boolean alertaComHora = d.alerta() == Alerta.NA_HORA || d.alerta() == Alerta.UMA_HORA_ANTES;
        if (dataFim != null && alertaComHora)
            throw new RegraDeNegocioException("Um período não tem hora: escolha o alerta no dia ou na véspera");
        if (hora == null && alertaComHora)
            throw new RegraDeNegocioException("Para avisar na hora ou 1 h antes, informe a hora");
        Repeticao repeticao = d.repeticao() == null ? Repeticao.NAO : d.repeticao();
        if (repeticao.repete() && dataFim != null)
            throw new RegraDeNegocioException("Um período de vários dias não se repete: marque um dia só");
        if (repeticao.repete() && d.repetirAte() != null && d.repetirAte().isBefore(d.data()))
            throw new RegraDeNegocioException("A repetição termina antes da primeira data");
        if (c.mudaQuando(d.data(), dataFim, hora) && aindaVaiAcontecer(d.data(), dataFim, hora)) c.marcarConcluido(false);
        c.definir(d.titulo(), d.data(), dataFim, hora, vazioViraNulo(d.local()), vazioViraNulo(d.observacao()), d.alerta(),
                repeticao, d.repetirAte());
        if (c.todasAsDatasPuladas())
            throw new RegraDeNegocioException(
                    "Todas as datas até esse fim foram puladas: escolha um fim mais longe ou exclua o compromisso");
        c.alteradoEm(relogio.instant());
    }

    private boolean aindaVaiAcontecer(LocalDate data, LocalDate dataFim, LocalTime hora) {
        if (hora != null) return !data.atTime(hora).isBefore(LocalDateTime.now(relogio));
        LocalDate ultimoDia = dataFim == null ? data : dataFim;
        return !ultimoDia.isBefore(LocalDate.now(relogio));
    }

    private static Optional<LocalDate> fimDoPeriodo(CompromissoInput d) {
        if (d.dataFim() == null || d.dataFim().equals(d.data())) return Optional.empty();
        if (d.dataFim().isBefore(d.data())) throw new RegraDeNegocioException("O último dia vem antes do primeiro");
        if (ChronoUnit.DAYS.between(d.data(), d.dataFim()) >= DIAS_POR_PERIODO)
            throw new RegraDeNegocioException("Um período pode ter até " + DIAS_POR_PERIODO + " dias");
        return Optional.of(d.dataFim());
    }

    private Compromisso meu(UUID id) {
        Long pessoaId = usuarioLogado.atual().getPessoaId();
        return compromissos.findById(id).filter(c -> c.ehDe(pessoaId))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Compromisso não encontrado"));
    }

    private static String vazioViraNulo(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
