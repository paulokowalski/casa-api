package com.kowalski.casaapi.precos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public final class PrecosDtos {

    private PrecosDtos() {
    }

    @Schema(description = "Produto monitorado pelo robô de preços (Buscapé, KaBuM! e Eneba)")
    public record ProdutoInput(
            @Schema(description = "Nome único do produto", example = "iPhone 17 Pro Max 256GB")
            @NotBlank(message = "Informe o nome do produto")
            @Size(max = 80, message = "O nome pode ter até 80 letras") String nome,
            @Schema(description = "false = pausado (o robô não busca, o histórico fica)", example = "true") Boolean ativo,
            @Schema(description = "O que pesquisar nas lojas", example = "iphone 17 pro max")
            @NotBlank(message = "Informe o que pesquisar nas lojas")
            @Size(max = 120, message = "O termo de busca pode ter até 120 letras") String termoBusca,
            @Schema(description = "Todas precisam aparecer no título do anúncio; | = um ou outro",
                    example = "[\"iphone 17 pro max\", \"256gb\"]") List<String> deveConter,
            @Schema(description = "Descarta o anúncio se alguma aparecer no título", example = "[\"vitrine\"]")
            List<String> naoConter,
            @Schema(description = "Alerta quando o preço ficar igual ou abaixo disto (R$)", example = "8999")
            @Positive(message = "O preço-alvo precisa ser maior que zero")
            @Digits(integer = 10, fraction = 2, message = "Preço-alvo inválido") BigDecimal precoAlvo,
            @Schema(description = "Anúncios abaixo disto são ignorados (acessório ou golpe)", example = "5000")
            @Positive(message = "O preço mínimo precisa ser maior que zero")
            @Digits(integer = 10, fraction = 2, message = "Preço mínimo inválido") BigDecimal precoMinimo,
            @Schema(description = "Alerta quando o preço ficar X% abaixo da média de 30 dias", example = "10")
            @Min(value = 1, message = "A queda para alerta fica entre 1% e 90%")
            @Max(value = 90, message = "A queda para alerta fica entre 1% e 90%") Integer quedaPct) {
    }

    @Schema(description = "Produtos, histórico de preços e alertas do robô de preços")
    public record PainelPrecos(
            @Schema(description = "Último envio do robô (vazio = robô ainda não rodou)") OffsetDateTime geradoEm,
            @Schema(description = "De quantas em quantas horas o robô busca", example = "3") Double intervaloHoras,
            @Schema(description = "Robô sem enviar há mais de duas rodadas") boolean desatualizado,
            @Schema(description = "Dias do período pedido (0 = tudo)", example = "30") int dias,
            @Schema(description = "busca (um ponto por busca) ou dia (menor preço de cada dia)", example = "busca") String agrupamento,
            List<ProdutoResponse> produtos,
            @Schema(description = "Alertas de preço bom enviados no Telegram, mais recentes primeiro") List<AlertaResponse> alertas) {
    }

    public record ProdutoResponse(long id, String nome, boolean ativo, String termoBusca, List<String> deveConter,
                                  List<String> naoConter, BigDecimal precoAlvo, BigDecimal precoMinimo, int quedaPct,
                                  @Schema(description = "Vazio = ainda sem buscas") Resumo resumo,
                                  @Schema(description = "Pontos do período pedido") List<Ponto> pontos) {

        static ProdutoResponse de(ProdutoMonitorado p, Resumo resumo, List<Ponto> pontos) {
            return new ProdutoResponse(p.getId(), p.getNome(), p.isAtivo(), p.getTermoBusca(), p.getDeveConter(),
                    p.getNaoConter(), p.getPrecoAlvo(), p.getPrecoMinimo(), p.getQuedaPct(), resumo, pontos);
        }
    }

    @Schema(description = "Último e menor preço, maior e total de buscas de todo o histórico; média dos últimos 30 dias. "
            + "Cada busca (rodada do robô) vale pelo menor preço entre as fontes")
    public record Resumo(Oferta ultimo, Oferta minimo, BigDecimal maximo, BigDecimal media30Dias, long buscas,
                         @Schema(description = "Melhor oferta de cada fonte na última busca, mais barata primeiro")
                         List<Oferta> fontes) {
    }

    public record Oferta(OffsetDateTime em, BigDecimal preco, String loja, String fonte, String titulo, String url) {
    }

    public record Ponto(OffsetDateTime em, BigDecimal preco, String loja) {
    }

    public record AlertaResponse(long produtoId, String produto, BigDecimal preco, String loja, String url,
                                 String motivos, OffsetDateTime em) {
    }
}
