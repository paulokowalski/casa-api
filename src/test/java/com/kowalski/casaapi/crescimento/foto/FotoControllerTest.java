package com.kowalski.casaapi.crescimento.foto;

import com.kowalski.casaapi.crescimento.comum.NaoAutenticadoException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class FotoControllerTest {

    private static final byte[] CHAVE_DE_TESTE = "chave-de-teste-com-pelo-menos-32-bytes".getBytes(StandardCharsets.UTF_8);

    private final FotoController controller = new FotoController(mock(FotoService.class),
            Clock.fixed(Instant.parse("2026-12-18T12:00:00Z"), ZoneId.of("America/Sao_Paulo")));

    @Test
    void abrirAsFotosSemBearerPedeLogin() {
        assertThatThrownBy(() -> controller.abrirSessao("Basic abc", new MockHttpServletRequest()))
                .isInstanceOf(NaoAutenticadoException.class)
                .hasMessage("Entre no sistema para ver as fotos");
    }

    @Test
    void abrirAsFotosComTokenIlegivelPedeLogin() {
        assertThatThrownBy(() -> controller.abrirSessao("Bearer nao-e-um-jwt", new MockHttpServletRequest()))
                .isInstanceOf(NaoAutenticadoException.class)
                .hasMessage("Entre no sistema para ver as fotos");
    }

    @Test
    void abrirAsFotosComTokenSemVencimentoPedeLogin() throws JOSEException {
        String bearer = "Bearer " + tokenSemVencimento();

        assertThatThrownBy(() -> controller.abrirSessao(bearer, new MockHttpServletRequest()))
                .isInstanceOf(NaoAutenticadoException.class)
                .hasMessage("Entre no sistema para ver as fotos");
    }

    private static String tokenSemVencimento() throws JOSEException {
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder().subject("usuario").build());
        jwt.sign(new MACSigner(CHAVE_DE_TESTE));
        return jwt.serialize();
    }
}
