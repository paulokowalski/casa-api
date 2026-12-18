package com.kowalski.casaapi.crescimento.api;

import com.kowalski.casaapi.crescimento.comum.NaoAutenticadoException;
import com.kowalski.casaapi.crescimento.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CrescimentoExceptionHandlerTest {

    @RestController
    static class ControllerQueRecusa {

        @PostMapping("/medicao")
        void medirAntesDoNascimento() {
            throw new RegraDeNegocioException("A data é anterior ao nascimento");
        }

        @PostMapping("/sessao")
        void abrirSemLogin() {
            throw new NaoAutenticadoException("Entre no sistema para ver as fotos");
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControllerQueRecusa())
            .setControllerAdvice(new CrescimentoExceptionHandler())
            .build();

    @Test
    void regraDeNegocioRecusadaResponde400ComAMensagemDaRegra() throws Exception {
        mvc.perform(post("/medicao"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A data é anterior ao nascimento"));
    }

    @Test
    void semLoginResponde401ComAMensagem() throws Exception {
        mvc.perform(post("/sessao"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Entre no sistema para ver as fotos"));
    }
}
