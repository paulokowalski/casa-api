package com.kowalski.casaapi.errotela;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Erro que derrubou uma tela do front")
public record ErroDaTelaInput(
        @Schema(description = "Nome e mensagem do erro", example = "TypeError: Failed to fetch dynamically imported module") String mensagem,
        @Schema(description = "Pilha de chamadas do JavaScript") String pilha,
        @Schema(description = "Pilha de componentes do React") String componentes,
        @Schema(description = "Endereço da tela, sem parâmetros", example = "/gestao-financeira") String tela,
        @Schema(description = "Versão do front", example = "1.6.1") String versao,
        @Schema(description = "Navegador (user agent)") String navegador) {

    static final int LIMITE_TEXTO = 4000;
    static final int LIMITE_LINHA = 500;

    public ErroDaTelaInput {
        mensagem = umaLinha(mensagem);
        pilha = cortar(pilha, LIMITE_TEXTO);
        componentes = cortar(componentes, LIMITE_TEXTO);
        tela = umaLinha(tela);
        versao = umaLinha(versao);
        navegador = umaLinha(navegador);
    }

    private static String umaLinha(String texto) {
        return texto == null ? "" : cortar(texto.replaceAll("[\\r\\n\\t]+", " ").strip(), LIMITE_LINHA);
    }

    private static String cortar(String texto, int limite) {
        if (texto == null) return "";
        return texto.length() <= limite ? texto : texto.substring(0, limite) + "…";
    }
}
