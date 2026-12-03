package com.kowalski.casaapi.crescimento.diario;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DiarioControllerTest {

    final RegistroService service = mock(RegistroService.class);
    final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DiarioController(service)).build();

    @Test
    void retornoRealizadoAceitaDataIso() throws Exception {
        UUID criancaId = UUID.randomUUID();

        mvc.perform(post("/v1/crescimento/criancas/{id}/retornos/2026-12-02/realizado", criancaId))
                .andExpect(status().isNoContent());

        verify(service).marcarRetornoRealizado(criancaId, LocalDate.of(2026, 12, 2));
    }
}
