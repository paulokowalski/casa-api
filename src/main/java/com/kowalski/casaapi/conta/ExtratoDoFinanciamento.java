package com.kowalski.casaapi.conta;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.util.Assert;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.kowalski.casaapi.comum.Competencias.formatar;
import static com.kowalski.casaapi.comum.Competencias.vencimento;

@Schema(description = "Vida de um financiamento: todas as parcelas, da primeira à última, com a situação de cada uma")
public record ExtratoDoFinanciamento(
        @Schema(description = "Id da conta") UUID contaId,
        @Schema(description = "Descrição da conta", example = "Financiamento do carro") String descricao,
        @Schema(description = "Categoria da conta", example = "Transporte") String categoria,
        @Schema(description = "Valor cadastrado da parcela", example = "1250.00") BigDecimal valorParcela,
        @Schema(description = "Total de parcelas do contrato", example = "48") int totalParcelas,
        @Schema(description = "Juros ao mês (%), se informado", example = "1.2900") BigDecimal jurosMes,
        @Schema(description = "A conta é em débito automático", example = "false") boolean debitoAutomatico,
        @Schema(description = "Mês da primeira parcela (aaaa-mm), contando as de antes do cadastro", example = "2024-03") String primeiroMes,
        @Schema(description = "Mês da última parcela a pagar (aaaa-mm), já sem as antecipadas", example = "2027-10") String ultimoMes,
        @Schema(description = "Mês da última parcela do contrato original (aaaa-mm)", example = "2028-02") String ultimoMesOriginal,
        @Schema(description = "Totais por situação") Resumo resumo,
        @Schema(description = "Parcelas, da primeira à última") List<Parcela> parcelas) {

    @Schema(description = "Situação de uma parcela")
    public enum Situacao {
        @Schema(description = "Venceu antes de a conta ser cadastrada; considerada paga") ANTES_DO_CADASTRO,
        PAGA,
        ATRASADA,
        A_VENCER,
        @Schema(description = "Paga antes do vencimento, numa antecipação") ANTECIPADA,
        @Schema(description = "Não é mais cobrada: a conta foi encerrada antes do fim do contrato") ENCERRADA
    }

    @Schema(description = "Uma parcela do financiamento")
    public record Parcela(
            @Schema(description = "Número da parcela", example = "12") int numero,
            @Schema(description = "Mês (aaaa-mm)", example = "2025-02") String competencia,
            @Schema(description = "Data de vencimento", example = "2025-02-10") LocalDate vencimento,
            @Schema(description = "Valor da parcela", example = "1250.00") BigDecimal valor,
            @Schema(description = "Situação") Situacao situacao,
            @Schema(description = "Data do pagamento, quando foi registrada") LocalDate dataPagamento) {
    }

    @Schema(description = "Quantidade e valor das parcelas em cada situação")
    public record Resumo(
            @Schema(description = "Soma de todas as parcelas no valor cheio", example = "60000.00") BigDecimal valorTotal,
            int pagas,
            @Schema(description = "Pago, contando as parcelas de antes do cadastro") BigDecimal valorPago,
            int antecipadas,
            @Schema(description = "Parcelas antecipadas no valor cheio (sem o desconto)") BigDecimal valorAntecipado,
            int atrasadas,
            BigDecimal valorAtrasado,
            int aVencer,
            BigDecimal valorAVencer,
            @Schema(description = "Parcelas que deixaram de ser cobradas porque a conta foi encerrada antes do fim") int encerradas,
            BigDecimal valorEncerrado) {

        static Resumo de(List<Parcela> parcelas) {
            var porSituacao = parcelas.stream().collect(Collectors.groupingBy(Parcela::situacao));
            var pagas = new ArrayList<Parcela>(porSituacao.getOrDefault(Situacao.PAGA, List.of()));
            pagas.addAll(porSituacao.getOrDefault(Situacao.ANTES_DO_CADASTRO, List.of()));
            var antecipadas = porSituacao.getOrDefault(Situacao.ANTECIPADA, List.of());
            var atrasadas = porSituacao.getOrDefault(Situacao.ATRASADA, List.of());
            var aVencer = porSituacao.getOrDefault(Situacao.A_VENCER, List.of());
            var encerradas = porSituacao.getOrDefault(Situacao.ENCERRADA, List.of());
            return new Resumo(soma(parcelas), pagas.size(), soma(pagas), antecipadas.size(), soma(antecipadas),
                    atrasadas.size(), soma(atrasadas), aVencer.size(), soma(aVencer), encerradas.size(), soma(encerradas));
        }

        private static BigDecimal soma(List<Parcela> parcelas) {
            return parcelas.stream().map(Parcela::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    static ExtratoDoFinanciamento de(Conta conta, List<ContaLancamento> lancamentos, LocalDate hoje) {
        Assert.isTrue(conta.getTipo() == TipoConta.PARCELADA, "Só uma conta parcelada tem extrato de parcelas");
        Map<LocalDate, ContaLancamento> doMes = lancamentos.stream()
                .collect(Collectors.toMap(ContaLancamento::getCompetencia, Function.identity(), (a, _) -> a));

        int total = conta.getTotalParcelas();
        int primeiraAntecipada = total - conta.getParcelasAntecipadas() + 1;
        int ultimaCobrada = conta.ultimaParcelaCobrada();
        List<Parcela> parcelas = new ArrayList<>(total);
        for (int numero = 1; numero <= total; numero++) {
            LocalDate competencia = conta.getCompetenciaInicio().plusMonths((long) numero - conta.getParcelaInicial());
            parcelas.add(parcela(conta, numero, competencia, primeiraAntecipada, ultimaCobrada, doMes.get(competencia), hoje));
        }

        return new ExtratoDoFinanciamento(
                conta.getId(),
                conta.getDescricao(),
                conta.getCategoria() != null ? conta.getCategoria().getNome() : null,
                conta.getValor(),
                total,
                conta.getJurosMes(),
                conta.isDebitoAutomatico(),
                parcelas.getFirst().competencia(),
                formatar(conta.getCompetenciaFim()),
                parcelas.getLast().competencia(),
                Resumo.de(parcelas),
                List.copyOf(parcelas));
    }

    private static Parcela parcela(Conta conta, int numero, LocalDate competencia, int primeiraAntecipada, int ultimaCobrada,
                                   ContaLancamento lancamento, LocalDate hoje) {
        if (numero < conta.getParcelaInicial()) return parcelaFora(conta, numero, competencia, Situacao.ANTES_DO_CADASTRO);
        if (numero >= primeiraAntecipada) return parcelaFora(conta, numero, competencia, Situacao.ANTECIPADA);
        if (numero > ultimaCobrada) return parcelaFora(conta, numero, competencia, Situacao.ENCERRADA);
        if (lancamento != null) return parcelaDoLancamento(numero, lancamento, hoje);
        return parcelaPrevista(conta, numero, competencia, hoje);
    }

    private static Parcela parcelaFora(Conta conta, int numero, LocalDate competencia, Situacao situacao) {
        return new Parcela(numero, formatar(competencia), vencimento(competencia, conta.getDiaVencimento()),
                conta.getValor(), situacao, null);
    }

    private static Parcela parcelaPrevista(Conta conta, int numero, LocalDate competencia, LocalDate hoje) {
        LocalDate vence = vencimento(competencia, conta.getDiaVencimento());
        boolean pagaNoDebito = conta.isDebitoAutomatico() && !vence.isAfter(hoje);
        return new Parcela(numero, formatar(competencia), vence, conta.getValor(), situacaoPeloVencimento(vence, pagaNoDebito, hoje),
                pagaNoDebito ? vence : null);
    }

    private static Parcela parcelaDoLancamento(int numero, ContaLancamento lancamento, LocalDate hoje) {
        boolean paga = lancamento.isPaga() || lancamento.baixaAutomaticaPendenteEm(hoje);
        LocalDate dataPagamento = lancamento.isPaga() ? lancamento.getDataPagamento() : null;
        if (paga && dataPagamento == null) dataPagamento = lancamento.getVencimento();
        return new Parcela(numero, formatar(lancamento.getCompetencia()), lancamento.getVencimento(), lancamento.getValor(),
                situacaoPeloVencimento(lancamento.getVencimento(), paga, hoje), dataPagamento);
    }

    private static Situacao situacaoPeloVencimento(LocalDate vence, boolean paga, LocalDate hoje) {
        if (paga) return Situacao.PAGA;
        return vence.isBefore(hoje) ? Situacao.ATRASADA : Situacao.A_VENCER;
    }
}
