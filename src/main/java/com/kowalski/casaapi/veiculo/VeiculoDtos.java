package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.carro.ValorFipeDoMes;
import com.kowalski.casaapi.veiculo.CuidadoDtos.Acompanhamento;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoResponse;
import com.kowalski.casaapi.veiculo.CuidadoDtos.QuilometragemResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class VeiculoDtos {

    static final String CODIGO_FIPE = "\\d{6}-\\d";
    static final String ANO_MODELO = "\\d{4,5}-\\d{1,2}";

    private VeiculoDtos() {
    }

    @Schema(description = "Opção de uma lista da tabela FIPE (marca, modelo ou ano)")
    public record OpcaoFipe(@Schema(example = "59") String codigo, @Schema(example = "VW - VolksWagen") String nome) {
    }

    @Schema(description = "Valor de um carro na tabela FIPE do mês")
    public record ConsultaFipe(
            @Schema(example = "005329-5") String codigoFipe,
            @Schema(description = "Código do ano-modelo na FIPE (32000 = zero km)", example = "2011-3") String anoModelo,
            @Schema(example = "VW - VolksWagen") String marca,
            @Schema(example = "AMAROK CD2.0 16V/S CD2.0 16V TDI 4x2 Die") String modelo,
            @Schema(example = "2011") int ano,
            @Schema(example = "Diesel") String combustivel,
            @Schema(description = "Valor na tabela (R$)", example = "59777.00") BigDecimal valor,
            @Schema(description = "Mês da tabela (MM/AAAA)", example = "11/2026") String mesReferencia) {

        ValorFipeDoMes paraHistorico() {
            return new ValorFipeDoMes(codigoFipe, anoModelo, mesReferencia, combustivel, marca, modelo, String.valueOf(ano), valor);
        }
    }

    @Schema(description = "Ficha técnica preenchida à mão (todos os campos são opcionais)")
    public record FichaTecnica(
            @Schema(example = "ABC1D23")
            @Pattern(regexp = "(?i)[A-Z]{3}-?\\d[A-Z0-9]\\d{2}", message = "Placa inválida (ex.: ABC1D23 ou ABC-1234)") String placa,
            @Schema(example = "Prata") @Size(max = 30, message = "A cor pode ter até 30 letras") String cor,
            @Schema(example = "2.0 16V turbo diesel") @Size(max = 60, message = "O motor pode ter até 60 letras") String motor,
            @Schema(example = "180")
            @Positive(message = "A potência precisa ser maior que zero")
            @Max(value = 2000, message = "Potência inválida") Integer potenciaCv,
            @Schema(example = "Automático") @Size(max = 30, message = "O câmbio pode ter até 30 letras") String cambio,
            @Schema(description = "km/l na cidade", example = "9.5")
            @Positive(message = "O consumo na cidade precisa ser maior que zero")
            @Digits(integer = 3, fraction = 1, message = "Consumo na cidade inválido (ex.: 9,5)") BigDecimal consumoCidade,
            @Schema(description = "km/l na estrada", example = "12.3")
            @Positive(message = "O consumo na estrada precisa ser maior que zero")
            @Digits(integer = 3, fraction = 1, message = "Consumo na estrada inválido (ex.: 12,3)") BigDecimal consumoEstrada,
            @Schema(description = "Última quilometragem; se mudar, vira um registro novo com a data de hoje", example = "45000")
            @PositiveOrZero(message = "A quilometragem não pode ser negativa")
            @Max(value = CuidadoDtos.KM_MAXIMO, message = CuidadoDtos.KM_ALTO_DEMAIS) Integer quilometragem,
            @Size(max = 500, message = "As observações podem ter até 500 letras") String observacoes,
            @Schema(description = "Link do manual do carro", example = "https://www.montadora.com.br/manual.pdf")
            @Size(max = 500, message = "O link do manual pode ter até 500 letras")
            @Pattern(regexp = "https?://\\S+", message = "Link do manual inválido (ex.: https://www.montadora.com.br/manual.pdf)")
            String manualUrl) {

        static final FichaTecnica VAZIA = new FichaTecnica(null, null, null, null, null, null, null, null, null, null);
    }

    @Schema(description = "Carro a monitorar na tabela FIPE")
    public record VeiculoInput(
            @Schema(description = "Nome para reconhecer o carro", example = "Carro da família")
            @NotBlank(message = "Informe um nome para o carro")
            @Size(max = 60, message = "O nome pode ter até 60 letras") String apelido,
            @Schema(example = "005329-5")
            @NotBlank(message = "Informe o código FIPE")
            @Pattern(regexp = CODIGO_FIPE, message = "Código FIPE inválido (ex.: 005329-5)") String codigoFipe,
            @Schema(description = "Código do ano-modelo na FIPE", example = "2011-3")
            @NotBlank(message = "Escolha o ano-modelo")
            @Pattern(regexp = ANO_MODELO, message = "Ano-modelo inválido (ex.: 2011-3)") String anoModelo,
            @Valid FichaTecnica ficha) {
    }

    @Schema(description = "Valor FIPE de um mês")
    public record PontoFipe(@Schema(example = "11/2026") String mesReferencia, BigDecimal valor) {
    }

    @Schema(description = "Carro monitorado, com os dados da FIPE, a ficha técnica e o histórico de valores")
    public record VeiculoResponse(
            UUID id, String apelido, String codigoFipe, String anoModelo, String marca, String modelo,
            @Schema(description = "Ano-modelo (32000 = zero km)", example = "2011") int ano, String combustivel,
            FichaTecnica ficha,
            @Schema(description = "Último valor registrado (vazio = ainda sem histórico)") BigDecimal valorAtual,
            @Schema(description = "Mês do último valor (MM/AAAA)") String mesReferencia,
            @Schema(description = "Valores mês a mês, do mais antigo ao mais recente") List<PontoFipe> historico,
            Instant atualizadoEm,
            @Schema(description = "Última quilometragem registrada (vazio = nunca informada)") QuilometragemResponse quilometragem,
            @Schema(description = "Cuidados do carro, o que vence antes primeiro") List<CuidadoResponse> cuidados) {

        static VeiculoResponse de(Veiculo v, List<PontoFipe> historico, Acompanhamento acompanhamento) {
            var quilometragem = acompanhamento.quilometragem();
            var ultimo = historico.isEmpty() ? null : historico.getLast();
            var ficha = new FichaTecnica(v.getPlaca(), v.getCor(), v.getMotor(),
                    v.getPotenciaCv() == null ? null : v.getPotenciaCv().intValue(), v.getCambio(), v.getConsumoCidade(),
                    v.getConsumoEstrada(), quilometragem == null ? null : quilometragem.km(), v.getObservacoes(),
                    v.getManualUrl());
            return new VeiculoResponse(v.getId(), v.getApelido(), v.getCodigoFipe(), v.getAnoModelo(), v.getMarca(),
                    v.getModelo(), v.getAno(), v.getCombustivel(), ficha, ultimo == null ? null : ultimo.valor(),
                    ultimo == null ? null : ultimo.mesReferencia(), historico, v.getAtualizadoEm(), quilometragem,
                    acompanhamento.cuidados());
        }
    }
}
