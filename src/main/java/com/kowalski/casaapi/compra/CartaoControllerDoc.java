package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.compra.CartaoDtos.CartaoInput;
import com.kowalski.casaapi.compra.CartaoDtos.CartaoResponse;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaDoCartao;
import com.kowalski.casaapi.compra.CartaoDtos.FaturaEmAberto;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFatura;
import com.kowalski.casaapi.compra.CartaoDtos.SituacaoDaFaturaInput;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;

@Tag(name = "Cartões", description = "Cadastro dos cartões de crédito (só administrador)")
interface CartaoControllerDoc {

    @Operation(summary = "Cartões", description = "Em ordem de nome, com o dia de vencimento da fatura e quantas compras usam cada um.")
    List<CartaoResponse> listar();

    @Operation(summary = "Fatura em aberto de cada cartão",
            description = "A fatura não paga mais antiga de cada cartão, a partir de 12 meses atrás, com o total de todas as pessoas. "
                    + "Fatura zerada ou com crédito não conta; cartão sem fatura em aberto não aparece.")
    List<FaturaEmAberto> faturasEmAberto();

    @Operation(summary = "Faturas do cartão",
            description = "Parcelas de todas as compras do cartão, de todas as pessoas, agrupadas pelo mês em que vencem, "
                    + "do mês mais recente para o mais antigo, com o total de cada fatura e se ela está paga.")
    List<FaturaDoCartao> faturas(UUID id);

    @Operation(summary = "Marcar fatura do cartão como paga ou não paga",
            description = "Sem data do pagamento, vale a data de hoje.")
    SituacaoDaFatura marcarFatura(UUID id,
                                  @Parameter(description = "Ano", example = "2026") int ano,
                                  @Parameter(description = "Mês (1 a 12)", example = "12") int mes,
                                  @Valid SituacaoDaFaturaInput dados);

    @Operation(summary = "Cadastrar cartão")
    CartaoResponse criar(@Valid CartaoInput dados);

    @Operation(summary = "Alterar cartão", description = "O dia de vencimento é o que a agenda usa para a fatura.")
    CartaoResponse atualizar(UUID id, @Valid CartaoInput dados);

    @Operation(summary = "Excluir cartão", description = "Só cartão sem compras.")
    void excluir(UUID id);
}
