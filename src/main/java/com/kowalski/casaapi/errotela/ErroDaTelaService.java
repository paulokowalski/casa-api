package com.kowalski.casaapi.errotela;

import com.kowalski.casaapi.pessoa.UsuarioLogado;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ErroDaTelaService {

    static final String NOME_DO_LOG = "casa.erros-tela";
    private static final Logger LOG = LoggerFactory.getLogger(NOME_DO_LOG);

    private final UsuarioLogado usuarioLogado;

    public void registrar(ErroDaTelaInput erro) {
        LOG.warn("ERRO-TELA tela={} pessoa={} versao={} navegador=\"{}\" erro=\"{}\"{}{}",
                erro.tela(), usuarioLogado.atual().getPessoaId(), erro.versao(), erro.navegador(), erro.mensagem(),
                bloco("pilha", erro.pilha()), bloco("componentes", erro.componentes()));
    }

    private static String bloco(String titulo, String texto) {
        if (texto.isBlank()) return "";
        return "%n  %s:%n    %s".formatted(titulo, texto.strip().replaceAll("\\R", "%n    ".formatted()));
    }
}
