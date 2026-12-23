package com.kowalski.casaapi.agenda;

import com.kowalski.casaapi.agenda.AgendaDtos.ItemAgenda;
import com.kowalski.casaapi.agenda.AgendaDtos.TipoItem;
import com.kowalski.casaapi.conta.ContaService;
import com.kowalski.casaapi.conta.LancamentoResponse;
import com.kowalski.casaapi.crescimento.agenda.AgendaService;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.CompromissoDaCrianca;
import com.kowalski.casaapi.crescimento.agenda.AgendaService.TipoCompromisso;
import com.kowalski.casaapi.fatura.FaturaResponse;
import com.kowalski.casaapi.fatura.FaturaService;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoDoCarro;
import com.kowalski.casaapi.veiculo.CuidadoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FontesDaAgenda {

    private final ContaService contas;
    private final FaturaService faturas;
    private final AgendaService crescimento;
    private final EventoGoogleRepository google;
    private final CuidadoService cuidados;

    public List<ItemAgenda> automaticos(Pessoa pessoa, LocalDate de, LocalDate ate) {
        List<ItemAgenda> r = new ArrayList<>();
        r.addAll(contas(pessoa.getId(), de, ate));
        r.addAll(faturas(pessoa.getId(), de, ate));
        r.addAll(crescimento(pessoa.getId(), de, ate));
        r.addAll(doGoogle(pessoa.getId(), de, ate));
        if (pessoa.ehAdmin()) r.addAll(cuidadosDosCarros(de, ate));
        return r;
    }

    private List<ItemAgenda> cuidadosDosCarros(LocalDate de, LocalDate ate) {
        return cuidados.emAberto().stream()
                .filter(c -> c.proximaData() != null && !c.proximaData().isBefore(de) && !c.proximaData().isAfter(ate))
                .map(c -> new ItemAgenda("cuidado:" + c.id(), TipoItem.CUIDADO, c.proximaData(), null, titulo(c), null, null,
                        null, false, null, null, "/carros"))
                .toList();
    }

    static String titulo(CuidadoDoCarro cuidado) {
        return cuidado.titulo() + " · " + cuidado.carro();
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
        return faturas.doPeriodo(pessoaId, de.withDayOfMonth(1), ate.withDayOfMonth(1)).stream()
                .filter(f -> f.total().signum() > 0)
                .filter(f -> f.vencimento() != null && !f.vencimento().isBefore(de) && !f.vencimento().isAfter(ate))
                .map(FontesDaAgenda::fatura).toList();
    }

    static ItemAgenda fatura(FaturaResponse f) {
        return new ItemAgenda("fatura:" + f.cartaoId() + ":" + f.competencia(), TipoItem.FATURA, f.vencimento(), null,
                "Fatura " + f.cartao(), null, null, f.total(), f.paga(), null, null, "/gestao-cartao");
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
            case CONSULTA -> "consultas";
            case MESVERSARIO -> "album";
        };
        String chave = c.tipo() == TipoCompromisso.CONSULTA ? "consulta:" + c.referencias().getFirst()
                : "crianca:" + x.criancaId() + ":" + c.tipo() + ":" + c.data();
        return new ItemAgenda(chave, tipo, c.data(), c.hora(), c.titulo() + " · " + primeiro, c.detalhe(), null, null, c.realizada(), null, null,
                "/crescimento?c=" + x.criancaId() + "&aba=" + aba);
    }
}
