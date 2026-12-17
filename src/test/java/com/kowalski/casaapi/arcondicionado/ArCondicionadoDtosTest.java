package com.kowalski.casaapi.arcondicionado;

import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Comando.Acao;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Envio;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.Leitura;
import com.kowalski.casaapi.arcondicionado.ArCondicionadoDtos.PotenciaNominal;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ArCondicionadoDtosTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();
    private static final String QUARTO = "climate.ar_condicionado_quarto";
    private static final List<String> APARELHOS_INVALIDOS = Arrays.asList(null, "", "sensor.quarto", "climate.Quarto",
            "climate.a;drop", "climate." + "a".repeat(91));

    private static List<String> mensagens(Object dados) {
        return VALIDADOR.validate(dados).stream().map(ConstraintViolation::getMessage).toList();
    }

    private static Leitura leitura(String aparelho) {
        return new Leitura(aparelho, "Quarto", "cool", 23.0, 25.0, 62.0, 1169.0);
    }

    @Test
    void envioComUmaLeituraValidaPassa() {
        assertThat(mensagens(new Envio(List.of(leitura(QUARTO))))).isEmpty();
        assertThat(mensagens(new Envio(List.of(leitura("climate." + "a".repeat(90)))))).isEmpty();
    }

    @Test
    void envioSemAparelhosERecusado() {
        assertThat(mensagens(new Envio(null))).containsExactly("Envie ao menos um aparelho");
        assertThat(mensagens(new Envio(List.of()))).containsExactly("Envie ao menos um aparelho");
    }

    @Test
    void leituraNulaNaListaERecusada() {
        List<Leitura> comNulo = new ArrayList<>();
        comNulo.add(null);
        assertThat(mensagens(new Envio(comNulo))).containsExactly("Leitura obrigatória");
    }

    @Test
    void leituraDeAparelhoQueNaoEClimaDoHaERecusada() {
        for (String aparelho : APARELHOS_INVALIDOS) {
            assertThat(mensagens(new Envio(List.of(leitura(QUARTO), leitura(aparelho))))).as(aparelho)
                    .containsExactly("aparelho deve ser o entity_id de um clima do Home Assistant (climate.xxx)");
        }
    }

    @Test
    void etiquetaValidaOuVaziaPassa() {
        assertThat(mensagens(new PotenciaNominal(QUARTO, 100.0))).isEmpty();
        assertThat(mensagens(new PotenciaNominal(QUARTO, 20_000.0))).isEmpty();
        assertThat(mensagens(new PotenciaNominal(QUARTO, null))).isEmpty();
    }

    @Test
    void etiquetaForaDe100A20000WERecusada() {
        for (Double watts : List.of(99.9, 20_000.1)) {
            assertThat(mensagens(new PotenciaNominal(QUARTO, watts))).as(String.valueOf(watts))
                    .containsExactly("A potência da etiqueta deve ficar entre 100 e 20000 W");
        }
    }

    @Test
    void etiquetaDeAparelhoQueNaoEClimaDoHaERecusada() {
        for (String aparelho : APARELHOS_INVALIDOS) {
            assertThat(mensagens(new PotenciaNominal(aparelho, 1000.0))).as(aparelho)
                    .containsExactly("aparelho deve ser um climate.* do Home Assistant");
        }
    }

    @Test
    void comandoValidoPassa() {
        assertThat(mensagens(new Comando(QUARTO, Acao.LIGAR, null, null))).isEmpty();
    }

    @Test
    void comandoParaAparelhoQueNaoEClimaDoHaERecusado() {
        for (String aparelho : APARELHOS_INVALIDOS) {
            assertThat(mensagens(new Comando(aparelho, Acao.LIGAR, null, null))).as(aparelho).containsExactly("Aparelho inválido");
        }
    }

    @Test
    void comandoSemAcaoERecusado() {
        assertThat(mensagens(new Comando(QUARTO, null, null, null)))
                .containsExactly("Informe a ação: LIGAR, DESLIGAR, TEMPERATURA ou MODO");
    }
}
