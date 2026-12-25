package com.kowalski.casaapi.passagens;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Schema(description = "Rotas do robô de passagens e o histórico de preços (schema passagens do Postgres)")
public record PassagensResponse(
        @Schema(description = "Último envio do robô ao Postgres") OffsetDateTime geradoEm,
        @Schema(description = "De quantas em quantas horas o robô busca", example = "1") double intervaloHoras,
        @Schema(example = "BRL") String moeda,
        @Schema(description = "Robô sem enviar há mais de duas rodadas") boolean desatualizado,
        @Schema(description = "O robô envia, mas não acha preço novo desde este momento (nulo = tudo certo)") OffsetDateTime semPrecoDesde,
        @Schema(description = "Máximo de buscas por rota em cada rodada", example = "30") int buscasPorRodada,
        @Schema(description = "Buscas necessárias para a média valer", example = "10") int minimoDaMedia,
        @Schema(description = "Dias do período pedido (0 = tudo)", example = "30") int dias,
        @Schema(description = "busca (um ponto por busca) ou dia (menor preço de cada dia)", example = "busca") String agrupamento,
        @Schema(description = "Rotas cadastradas, com `vencida` = nenhuma data de amanhã em diante, `primeiraIda` = a primeira "
                + "de amanhã em diante, `trintaDias` = faixa do melhor preço de cada dia (nula sem preço) e `validadeMinutos` = por "
                + "quanto tempo um preço vale como preço de agora") List<Map<String, Object>> rotas,
        @Schema(description = "Uma série por trecho e datas da rota (só viagens de amanhã em diante)") List<Serie> historico,
        @Schema(description = "Alertas de passagem barata enviados no Telegram, mais recentes primeiro") List<Alerta> alertas) {

    @Schema(description = "O melhor preço de cada dia nos últimos 30 dias, só com viagens de amanhã em diante")
    public record Faixa(int menor, int maior, @Schema(description = "Média dos melhores preços de cada dia") int media,
                        @Schema(description = "Dias com preço") int dias) { }

    @Schema(description = "Preços de um trecho e datas ao longo do tempo. Mínimo, máximo e buscas valem para a configuração atual da rota.")
    public record Serie(String rota, String origem, String destino, LocalDate ida, LocalDate volta, String url,
                        @Schema(description = "Pontos do período pedido") List<Ponto> pontos,
                        Ponto ultimo,
                        @Schema(description = "O último preço ainda vale como preço de agora") boolean recente,
                        Ponto minimo, int maximo,
                        @Schema(description = "Média de 30 dias do par origem e destino (nula = poucas buscas)") Integer media,
                        @Schema(description = "Buscas que entraram na média") long buscasDaMedia, long buscas) { }

    public record Ponto(OffsetDateTime em, int preco, String cias, Integer escalas) { }

    public record Alerta(String rota, String origem, String destino, LocalDate ida, LocalDate volta, int preco,
                         OffsetDateTime em,
                         @Schema(description = "Preço de agora do trecho, se ainda for igual ou menor que o avisado") Integer precoAgora) { }
}
