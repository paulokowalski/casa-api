package com.kowalski.casaapi.fatura;

import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import com.kowalski.casaapi.compra.CartaoService;
import com.kowalski.casaapi.compra.CompraService;
import com.kowalski.casaapi.compra.FaturaPagaDoCartao;
import com.kowalski.casaapi.compra.TotalDoCartaoNoMes;
import com.kowalski.casaapi.comum.RecursoNaoEncontradoException;
import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.kowalski.casaapi.comum.Competencias.mesesEntre;

@Service
@RequiredArgsConstructor
public class FaturaService {

    private static final int MAX_MESES_CONSULTA = 36;

    private final CompraService compras;
    private final CartaoService cartoes;
    private final UsuarioLogado usuarioLogado;

    @Transactional(readOnly = true)
    public List<FaturaResponse> doPeriodo(Long pessoaId, LocalDate de, LocalDate ate) {
        Regra.exigirInformado(pessoaId, "A pessoa é obrigatória");
        Regra.exigir(!ate.isBefore(de), "O fim do período deve ser depois do início");
        Regra.exigir(mesesEntre(de, ate) < MAX_MESES_CONSULTA, "Consulte no máximo " + MAX_MESES_CONSULTA + " meses por vez");

        List<TotalDoCartaoNoMes> totais = compras.totaisDosCartoes(pessoaId, YearMonth.from(de), YearMonth.from(ate));
        if (totais.isEmpty()) return List.of();

        Set<UUID> daPessoa = totais.stream().map(TotalDoCartaoNoMes::cartaoId).collect(Collectors.toSet());
        Map<FaturaPagaDoCartao.Id, LocalDate> pagamentos = cartoes.pagamentos(daPessoa, de, ate);
        return totais.stream()
                .map(t -> FaturaResponse.de(t, pagamentos.get(new FaturaPagaDoCartao.Id(t.cartaoId(), t.competencia().atDay(1)))))
                .toList();
    }

    @Transactional
    public SituacaoDaFatura marcar(UUID cartaoId, LocalDate competencia, SituacaoDaFaturaInput dados) {
        if (!podeMarcar(cartaoId, competencia)) throw new RecursoNaoEncontradoException("Fatura não encontrada");
        return cartoes.marcarFatura(cartaoId, competencia, dados);
    }

    private boolean podeMarcar(UUID cartaoId, LocalDate competencia) {
        return usuarioLogado.isAdmin()
                || compras.temParcelaNoCartao(usuarioLogado.atual().getPessoaId(), cartaoId, YearMonth.from(competencia));
    }
}
