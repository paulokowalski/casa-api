package com.kowalski.casaapi.compra;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.util.StringUtils;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;


@Schema(description = "Lista de parcelas")
public record CompraResponse(
        @Schema(description = "Parcelas encontradas") List<CompraParcelaResponse> compras) {

    public static final String TODAS_AS_PARCELAS = "TODOS";

    public static CompraResponse de(List<CompraParcela> compras) {
        return de(compras, TODAS_AS_PARCELAS);
    }

    public static CompraResponse de(List<CompraParcela> compras, String ultimaParcelaSelecionado){
        var compraParcelaResponse = compras.stream().map(CompraResponse::newCompraParcelaResponse).toList();
        if(StringUtils.hasText(ultimaParcelaSelecionado) && !ultimaParcelaSelecionado.equalsIgnoreCase(TODAS_AS_PARCELAS)){
            compraParcelaResponse = compraParcelaResponse.stream().filter(compra -> removerAcentos(compra.ultimaParcela()).equalsIgnoreCase(removerAcentos(ultimaParcelaSelecionado))).toList();
        }
        return new CompraResponse(compraParcelaResponse);
    }

    private static CompraParcelaResponse newCompraParcelaResponse(CompraParcela cp) {
        return new CompraParcelaResponse(
                cp.getCompra().getId().toString(),
                cp.getCompra().getNomeProduto().toUpperCase(Locale.ROOT),
                cp.getValorParcela(),
                cp.getDataParcela(),
                cp.getCompra().getDataCompra(),
                cp.getCompra().getPrimeiraFatura(),
                cp.getCompra().getNumeroParcelas(),
                cp.getNumeroParcela(),
                cp.isUltimaParcela() ? "SIM" : "NÃO",
                cp.getCompra().nomeDoCartao().toUpperCase(Locale.ROOT),
                cp.valorQueFalta(),
                cp.getCompra().nomeDaPessoa(),
                cp.getCompra().getValorProduto(),
                Objects.nonNull(cp.getCompra().getCategoria()) ? cp.getCompra().getCategoria().getNome().toUpperCase(Locale.ROOT) : "");
    }

    private static String removerAcentos(String valor) {
        return Normalizer.normalize(valor, Normalizer.Form.NFD).replaceAll("[^\\p{ASCII}]", "");
    }
}
