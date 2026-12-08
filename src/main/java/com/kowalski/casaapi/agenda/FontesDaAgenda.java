package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.comum.Competencias;
import com.kowalski.casaapi.compra.CompraService;
import com.kowalski.casaapi.compra.TotalDoCartao;
import com.kowalski.casaapi.conta.ContaService;
import com.kowalski.casaapi.conta.LancamentoResponse;
import com.kowalski.casaapi.crescimento.agenda.AgendaService;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.CompromissoDaCrianca;
import com.kowalski.casaapi.fatura.FaturaService;
import com.kowalski.casaapi.pessoa.Pessoa;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class FontesDaAgenda {

    private final ContaService contas;
    private final CompraService compras;
    private final FaturaService faturas;
    private final AgendaService crescimento;
    private final EventoGoogleRepository google;

    public List<ItemAgenda> automaticos(Pessoa pessoa, LocalDate de, LocalDate ate) {
        List<ItemAgenda> r = new ArrayList<>();
        r.addAll(contas(pessoa.getId(), de, ate));
        r.addAll(faturas(pessoa.getId(), de, ate));
        r.addAll(crescimento(pessoa.getId(), de, ate));
        r.addAll(doGoogle(pessoa.getId(), de, ate));
        return r;
    }

    List<ItemAgenda> contas(Long pessoaId, LocalDate de, LocalDate ate) {
        return contas.lancamentos(pessoaId, de.withDayOfMonth(1), ate.withDayOfMonth(1)).stream()
                .filter(l -> l.vencimento() != null && !l.vencimento().isBefore(de) && !l.vencimento().isAfter(ate))
                .map(FontesDaAgenda::conta).toList();
    }

    static ItemAgenda conta(LancamentoResponse l) {
        String detalhe = l.totalParcelas() != null ? "Parcela " + l.numeroParcela() + " de " + l.totalParcelas()
                : l.valorEstimado() ? "Valor estimado" : l.debitoAutomatico() ? "Débito automático" : null;
        return new ItemAgenda("conta:" + l.id(), TipoItem.CONTA, l.vencimento(), null, l.descricao(), detalhe, null, l.valor(),
                l.paga(), null, null, "/gestao-financeira");
    }

    List<ItemAgenda> faturas(Long pessoaId, LocalDate de, LocalDate ate) {
        List<ItemAgenda> r = new ArrayList<>();
        YearMonth primeiro = YearMonth.from(de);
        YearMonth ultimo = YearMonth.from(ate);
        Map<YearMonth, List<TotalDoCartao>> totais = compras.totaisDosCartoesComVencimento(pessoaId, primeiro, ultimo);
        if (totais.isEmpty()) return r;
        Set<YearMonth> pagos = faturas.mesesPagos(pessoaId, primeiro, ultimo);
        for (var doCartao : totais.entrySet()) {
            YearMonth mes = doCartao.getKey();
            LocalDate competencia = mes.atDay(1);
            List<ItemAgenda> doMes = new ArrayList<>();
            for (TotalDoCartao t : doCartao.getValue()) {
                LocalDate vencimento = Competencias.vencimento(competencia, t.diaVencimento());
                if (t.total().signum() <= 0 || vencimento.isBefore(de) || vencimento.isAfter(ate)) continue;
                doMes.add(new ItemAgenda("fatura:" + t.cartaoId() + ":" + mes, TipoItem.FATURA, vencimento, null,
                        "Fatura " + t.cartao(), null, null, t.total(), false, null, null, "/gestao-cartao"));
            }
            if (doMes.isEmpty()) continue;
            boolean paga = pagos.contains(mes);
            doMes.forEach(f -> r.add(paga ? comoPaga(f) : f));
        }
        return r;
    }

    private static ItemAgenda comoPaga(ItemAgenda f) {
        return new ItemAgenda(f.chave(), f.tipo(), f.data(), f.hora(), f.titulo(), f.detalhe(), f.local(), f.valor(), true,
                f.compromissoId(), f.alerta(), f.link());
    }

    List<ItemAgenda> doGoogle(Long pessoaId, LocalDate de, LocalDate ate) {
        return google.findByIdPessoaIdAndDataBetweenOrderByDataAscHoraAsc(pessoaId, de, ate).stream()
                .map(ConversaoGoogle::item).toList();
    }

    List<ItemAgenda> crescimento(Long pessoaId, LocalDate de, LocalDate ate) {
        return crescimento.doUsuario(pessoaId, de, ate).stream().map(FontesDaAgenda::daCrianca).toList();
    }

    static ItemAgenda daCrianca(CompromissoDaCrianca x) {
        var c = x.compromisso();
        String primeiro = x.crianca().strip().split("\\s+")[0];
        TipoItem tipo = switch (c.tipo()) {
            case VACINA -> TipoItem.VACINA;
            case CONSULTA -> TipoItem.CONSULTA;
            case MESVERSARIO -> TipoItem.MESVERSARIO;
        };
        String aba = switch (c.tipo()) {
            case VACINA -> "vacinas";
            case CONSULTA -> "diario";
            case MESVERSARIO -> "album";
        };
        return new ItemAgenda("crianca:" + x.criancaId() + ":" + c.tipo() + ":" + c.data(), tipo, c.data(), null,
                c.titulo() + " · " + primeiro, c.detalhe(), null, null, false, null, null,
                "/crescimento?c=" + x.criancaId() + "&aba=" + aba);
    }
}
