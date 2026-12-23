package com.kowalski.casaapi.arcondicionado;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ArCondicionadoDtos {

    static final String CLIMA_DO_HA = "climate\\.[a-z0-9_]{1,90}";
    private static final String LEITURA_DE_OUTRO_APARELHO = "aparelho deve ser o entity_id de um clima do Home Assistant (climate.xxx)";
    private static final String ETIQUETA_DE_OUTRO_APARELHO = "aparelho deve ser um climate.* do Home Assistant";
    private static final String ETIQUETA_FORA_DA_FAIXA = "A potência da etiqueta deve ficar entre 100 e 20000 W";
    private static final String COMANDO_PARA_OUTRO_APARELHO = "Aparelho inválido";

    private ArCondicionadoDtos() {
    }

    @Schema(description = "Leitura de um ar-condicionado no minuto")
    public record Leitura(
            @NotNull(message = LEITURA_DE_OUTRO_APARELHO) @Pattern(regexp = CLIMA_DO_HA, message = LEITURA_DE_OUTRO_APARELHO)
            @Schema(description = "entity_id do clima no Home Assistant", example = "climate.ar_condicionado_quarto")
            String aparelho,
            @Schema(description = "Nome amigável no HA", example = "Quarto") String nome,
            @Schema(description = "Estado do clima no HA: off, cool, heat, heat_cool, auto, dry, fan_only, unavailable ou unknown",
                    example = "cool") String modo,
            @Schema(description = "Temperatura ajustada (atributo temperature), °C", example = "23") Double ajustado,
            @Schema(description = "Temperatura do ambiente (atributo current_temperature), °C", example = "25") Double ambiente,
            @Schema(description = "Vida restante do filtro, %", example = "62") Double filtro,
            @Schema(description = "Potência medida pelo ar agora, W", example = "1169") Double potencia) {
    }

    @Schema(description = "Leituras que o Home Assistant envia a cada minuto, uma por aparelho")
    public record Envio(
            @NotEmpty(message = "Envie ao menos um aparelho")
            List<@NotNull(message = "Leitura obrigatória") @Valid Leitura> aparelhos) {
    }

    @Schema(description = "Situação de um aparelho agora")
    public record Aparelho(
            String aparelho,
            String nome,
            String modo,
            boolean ligado,
            Double ajustado,
            Double ambiente,
            Double filtro,
            @Schema(description = "Esforço do compressor: potência sobre a referência, ou a distância entre ambiente e ajustado sem referência") Esforco esforco,
            @Schema(description = "Quando chegou a última leitura") LocalDateTime recebidoEm,
            @Schema(description = "Última leitura com mais de 3 minutos") boolean desatualizado,
            @Schema(description = "Desde quando está ligado, desligado ou sem conexão; queda de conexão no meio não conta como mudança") LocalDateTime desde,
            @Schema(description = "O estado já vinha de antes das leituras consultadas: o tempo real é maior que o de desde")
            boolean desdeAntes,
            @Schema(description = "Minutos ligado hoje") long minutosLigadoHoje,
            @Schema(description = "Minutos seguidos com o compressor no máximo até agora (0 = não está no máximo)")
            long minutosNoMaximo,
            @Schema(description = "Minutos sem conexão com o Home Assistant até agora (0 = conectado)") long minutosSemConexao,
            @Schema(description = "Potência agora, W (null = o ar não mede)") Double potencia,
            @Schema(description = "Consumo de hoje, kWh, somando a potência minuto a minuto (null = sem medição)")
            Double kwhHoje,
            @Schema(description = "Potência da etiqueta cadastrada, W (null = não cadastrada)") Double potenciaNominal,
            @Schema(description = "Potência que vale 100% do esforço, W: histórico de 30 dias ou a etiqueta (null = esforço pela temperatura)")
            Double referencia,
            @Schema(description = "Quando vai desligar sozinho (null = não programado)") LocalDateTime desligaEm,
            @Schema(description = "Quando deveria ter desligado sozinho e não conseguiu (null = sem falha)") LocalDateTime naoDesligouEm,
            @Schema(description = "Avisa quando passar destas horas ligado (null = não avisa)") Integer limiteLigadoHoras) {

        Aparelho comRegua(Double potenciaNominal, Double referencia) {
            return new Aparelho(aparelho, nome, modo, ligado, ajustado, ambiente, filtro, esforco, recebidoEm, desatualizado,
                    desde, desdeAntes, minutosLigadoHoje, minutosNoMaximo, minutosSemConexao, potencia, kwhHoje, potenciaNominal, referencia,
                    desligaEm, naoDesligouEm, limiteLigadoHoras);
        }

        Aparelho comProgramacao(Programacao p) {
            return new Aparelho(aparelho, nome, modo, ligado, ajustado, ambiente, filtro, esforco, recebidoEm, desatualizado,
                    desde, desdeAntes, minutosLigadoHoje, minutosNoMaximo, minutosSemConexao, potencia, kwhHoje, potenciaNominal, referencia,
                    p.desligaEm(), p.naoDesligouEm(), p.limiteLigadoHoras());
        }
    }

    @Schema(description = "Potência da etiqueta de um ar")
    public record PotenciaNominal(
            @NotNull(message = ETIQUETA_DE_OUTRO_APARELHO) @Pattern(regexp = CLIMA_DO_HA, message = ETIQUETA_DE_OUTRO_APARELHO)
            String aparelho,
            @DecimalMin(value = "100", message = ETIQUETA_FORA_DA_FAIXA) @DecimalMax(value = "20000", message = ETIQUETA_FORA_DA_FAIXA)
            @Schema(description = "W; null apaga") Double watts) {
    }

    @Schema(description = "Comando para um ar, enviado ao Home Assistant")
    public record Comando(
            @NotNull(message = COMANDO_PARA_OUTRO_APARELHO) @Pattern(regexp = CLIMA_DO_HA, message = COMANDO_PARA_OUTRO_APARELHO)
            @Schema(example = "climate.ar_condicionado_quarto") String aparelho,
            @NotNull(message = "Informe a ação: LIGAR, DESLIGAR, TEMPERATURA ou MODO") Acao acao,
            @Schema(description = "°C, de 16 a 30; só em TEMPERATURA", example = "23") Double temperatura,
            @Schema(description = "cool, heat, dry, fan_only, heat_cool ou auto; só em MODO", example = "cool") String modo) {

        public enum Acao { LIGAR, DESLIGAR, TEMPERATURA, MODO }
    }

    @Schema(description = "Desligamento programado de um ar")
    public record Desligamento(
            @NotNull(message = COMANDO_PARA_OUTRO_APARELHO) @Pattern(regexp = CLIMA_DO_HA, message = COMANDO_PARA_OUTRO_APARELHO)
            @Schema(example = "climate.ar_condicionado_quarto") String aparelho,
            @Schema(description = "Daqui a quantas horas desligar: 1, 2, 4 ou 8; null cancela", example = "2") Integer horas) {
    }

    @Schema(description = "Horas ligado a partir das quais o ar vira aviso")
    public record LimiteLigado(
            @NotNull(message = COMANDO_PARA_OUTRO_APARELHO) @Pattern(regexp = CLIMA_DO_HA, message = COMANDO_PARA_OUTRO_APARELHO)
            @Schema(example = "climate.ar_condicionado_quarto") String aparelho,
            @Schema(description = "4, 6, 8, 10, 12, 16 ou 20; null não avisa", example = "16") Integer horas) {
    }

    public enum Nivel { CRITICO, ATENCAO, AVISO }

    public enum TipoAlerta { COMPRESSOR_NO_MAXIMO, AJUSTE_BAIXO, SEM_LEITURA, SEM_CONEXAO, NAO_DESLIGOU, LIGADO_DEMAIS }

    public record Alerta(String aparelho, String nome, Nivel nivel, TipoAlerta tipo, String titulo, String detalhe,
                         LocalDateTime desde) {
    }

    public record Agora(List<Aparelho> aparelhos, List<Alerta> alertas) {
    }

    @Schema(description = "Um minuto do dia")
    public record Ponto(String horario, Integer ligado, Double ajustado, Double ambiente, Esforco esforco,
                        Double potencia) {
    }

    @Schema(description = "Período contínuo com o compressor no máximo")
    public record Periodo(LocalDateTime inicio, LocalDateTime fim, long minutos) {
    }

    public record ResumoDia(
            LocalDate data,
            String aparelho,
            String nome,
            @Schema(description = "Minutos ligado") long minutosLigado,
            @Schema(description = "Minutos com o compressor no máximo") long minutosNoMaximo,
            @Schema(description = "Minutos com leitura do HA") long minutosComDados,
            @Schema(description = "Menor temperatura ajustada com o ar ligado, °C") Double menorAjustado,
            @Schema(description = "Maior temperatura do ambiente, °C") Double maiorAmbiente,
            @Schema(description = "Consumo no dia, kWh (null = sem medição)") Double kwh,
            @Schema(description = "Minutos com leitura, fora os de ar desligado, em que a potência não veio") long minutosSemPotencia) {
    }

    public record DiaDoAparelho(ResumoDia resumo, List<Periodo> noMaximo, List<Ponto> pontos) {
    }

    public record Dia(LocalDate data, List<DiaDoAparelho> aparelhos) {
    }

    @Schema(description = "Percentual do tempo ligado em cada hora do dia (0 a 23); null = hora sem leitura")
    public record Horas(String aparelho, String nome, List<Integer> percentualLigado) {
    }

    @Schema(description = "Consumo de um ar nas horas com geração solar registrada e quanto dele cabe na geração")
    public record ComSol(
            String aparelho,
            @Schema(description = "Consumo nas horas com geração registrada (a noite conta, com geração zero), kWh") double kwh,
            @Schema(description = "Parte que cabe na geração da mesma hora, dividida entre os ares pelo consumo, kWh. "
                    + "É o máximo possível: o resto da casa usa a mesma geração") double kwhComSol) {
    }
}
