package com.kowalski.casaapi.errotela;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.kowalski.casaapi.pessoa.Papel;
import com.kowalski.casaapi.pessoa.UsuarioAutenticado;
import com.kowalski.casaapi.pessoa.UsuarioLogado;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ErroDaTelaServiceTest {

    private final UsuarioLogado usuarioLogado = mock(UsuarioLogado.class);
    private final ErroDaTelaService service = new ErroDaTelaService(usuarioLogado);
    private final Logger log = (Logger) LoggerFactory.getLogger(ErroDaTelaService.NOME_DO_LOG);
    private final ListAppender<ILoggingEvent> gravados = new ListAppender<>();

    @BeforeEach
    void setUp() {
        when(usuarioLogado.atual()).thenReturn(new UsuarioAutenticado(7L, "Ana", Papel.USUARIO));
        gravados.start();
        log.addAppender(gravados);
    }

    @AfterEach
    void tearDown() {
        log.detachAppender(gravados);
    }

    @Test
    void gravaOErroComATelaAPessoaEAsPilhasRecuadas() {
        service.registrar(new ErroDaTelaInput("TypeError: x", "linha1\nlinha2", "", "/energia", "1.6.1", "Safari"));

        String linha = gravados.list.getFirst().getFormattedMessage();
        assertThat(linha).startsWith("ERRO-TELA tela=/energia pessoa=7 versao=1.6.1 navegador=\"Safari\" erro=\"TypeError: x\"");
        assertThat(linha.lines()).containsExactly(linha.lines().findFirst().orElseThrow(), "  pilha:", "    linha1", "    linha2");
    }
}
