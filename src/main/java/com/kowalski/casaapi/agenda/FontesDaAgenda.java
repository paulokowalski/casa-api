package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.comum.Competencias;
import com.kowalski.casaapi.compra.CompraService;
import com.kowalski.casaapi.conta.ContaService;
import com.kowalski.casaapi.conta.LancamentoResponse;
import com.kowalski.casaapi.crescimento.agenda.AgendaService;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.CompromissoDaCrianca;
import com.kowalski.casaapi.fatura.FaturaService;
import com.kowalski.casaapi.pessoa.Pessoa;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FontesDaAgenda {

    private final ContaService contas;
    private final CompraService compras;
    private final FaturaService faturas;
    private final AgendaService crescimento;

    public List<ItemAgenda> automaticos(Pessoa pessoa, LocalDate de, LocalDate ate) {
        List<ItemAgenda> r = new ArrayList<>();
        r.addAll(contas(pessoa.getId(), de, ate));
        r.addAll(faturas(pessoa, de, ate));
        r.addAll(crescimento(pessoa.getId(), de, ate));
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

    List<ItemAgenda> faturas(Pessoa pessoa, LocalDate de, LocalDate ate) {
        Integer dia = pessoa.getDiaVencimentoFatura();
        if (dia == null) return List.of();
        List<ItemAgenda> r = new ArrayList<>();
        for (YearMonth mes = YearMonth.from(de); !mes.isAfter(YearMonth.from(ate)); mes = mes.plusMonths(1)) {
            LocalDate competencia = mes.atDay(1);
            LocalDate vencimento = Competencias.vencimento(competencia, dia);
            if (vencimento.isBefore(de) || vencimento.isAfter(ate)) continue;
            BigDecimal valor = compras.totalDoCartaoNoMes(pessoa.getId(), mes);
            if (valor.signum() <= 0) continue;
            r.add(new ItemAgenda("fatura:" + mes, TipoItem.FATURA, vencimento, null, "Fatura do cartão", null, null, valor,
                    faturas.obter(pessoa.getId(), competencia).paga(), null, null, "/gestao-cartao"));
        }
        return r;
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
