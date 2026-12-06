package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.pessoa.PessoaService;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class TarifaEnergiaService {

    @Schema(description = "Valor pago por kWh na conta de luz, usado para calcular a economia da energia solar")
    public record TarifaEnergia(@Schema(description = "Reais por kWh; vazio = não informada", example = "0.95") BigDecimal reaisPorKwh) {
    }

    private final PessoaService pessoas;
    private final UsuarioLogado usuarioLogado;

    @Transactional(readOnly = true)
    public TarifaEnergia doUsuario() {
        return new TarifaEnergia(pessoas.referencia(usuarioLogado.atual().getPessoaId()).getTarifaEnergia());
    }

    @Transactional
    public TarifaEnergia salvar(TarifaEnergia dados) {
        BigDecimal valor = dados == null ? null : dados.reaisPorKwh();
        return new TarifaEnergia(pessoas.definirTarifaEnergia(usuarioLogado.atual().getPessoaId(), valor).getTarifaEnergia());
    }
}
