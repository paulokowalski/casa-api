package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;

public record RelatorioAnual(Year ano, SortedMap<Month, BigDecimal> producaoPorMes) {

    static final String CAMPO_ANO = "ano";
    private static final Pattern ANO = Pattern.compile("(19|20|21)\\d{2}");
    private static final Pattern MES = Pattern.compile("[1-9]|1[0-2]");

    static RelatorioAnual de(Map<String, String> campos) {
        if (campos == null) throw new RegraDeNegocioException("Informe o ano e a produção de cada mês");
        Year ano = ano(campos.get(CAMPO_ANO));
        var producao = new TreeMap<Month, BigDecimal>();
        campos.forEach((campo, valor) -> {
            if (campo.equals(CAMPO_ANO)) return;
            if (!MES.matcher(campo.strip()).matches())
                throw new RegraDeNegocioException("Campo desconhecido: '%s' (use 'ano' e os meses de 1 a 12)".formatted(campo));
            Month mes = Month.of(Integer.parseInt(campo.strip()));
            kwh(mes, valor).filter(kwh -> kwh.signum() > 0).ifPresent(kwh -> {
                if (producao.put(mes, kwh) != null) throw new RegraDeNegocioException("O mês " + mes.getValue() + " veio repetido");
            });
        });
        if (producao.isEmpty()) throw new RegraDeNegocioException("O relatório não tem produção em nenhum mês");
        return new RelatorioAnual(ano, producao);
    }

    SortedMap<YearMonth, BigDecimal> producaoPorCompetencia() {
        var porCompetencia = new TreeMap<YearMonth, BigDecimal>();
        producaoPorMes.forEach((mes, kwh) -> porCompetencia.put(ano.atMonth(mes), kwh));
        return porCompetencia;
    }

    private static Year ano(String valor) {
        if (valor == null || valor.isBlank()) throw new RegraDeNegocioException("Informe o ano do relatório");
        if (!ANO.matcher(valor.strip()).matches()) throw new RegraDeNegocioException("Ano inválido: " + valor);
        return Year.parse(valor.strip());
    }

    private static Optional<BigDecimal> kwh(Month mes, String valor) {
        if (valor == null || valor.isBlank()) return Optional.empty();
        BigDecimal kwh;
        try {
            kwh = new BigDecimal(comPontoDecimal(valor.strip()));
        } catch (NumberFormatException _) {
            throw new RegraDeNegocioException("Produção inválida no mês %d: %s".formatted(mes.getValue(), valor));
        }
        if (kwh.signum() < 0) throw new RegraDeNegocioException("Produção negativa no mês " + mes.getValue());
        kwh = GeracaoSolarMensal.arredondada(kwh);
        if (kwh.compareTo(GeracaoSolarMensal.ENERGIA_MAXIMA_KWH) > 0)
            throw new RegraDeNegocioException("Produção acima do limite no mês %d: %s (máximo %s kWh)"
                    .formatted(mes.getValue(), valor, GeracaoSolarMensal.ENERGIA_MAXIMA_KWH.toPlainString()));
        return Optional.of(kwh);
    }

    private static String comPontoDecimal(String valor) {
        boolean virgulaDecimal = valor.lastIndexOf(',') > valor.lastIndexOf('.');
        return virgulaDecimal ? valor.replace(".", "").replace(',', '.') : valor.replace(",", "");
    }
}
