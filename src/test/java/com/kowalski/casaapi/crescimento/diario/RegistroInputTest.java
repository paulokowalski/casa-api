package com.kowalski.casaapi.crescimento.diario;

import com.kowalski.casaapi.crescimento.diario.RegistroDtos.RegistroInput;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static com.kowalski.casaapi.comum.ValidadorComRelogio.HOJE;
import static com.kowalski.casaapi.comum.ValidadorComRelogio.mensagens;
import static org.assertj.core.api.Assertions.assertThat;

class RegistroInputTest {

    static RegistroInput registro(LocalDate data, TipoRegistro tipo, String texto, String profissional, String albumTitulo,
                                  Double peso, Double comprimento, Double perimetro) {
        return new RegistroInput(data, tipo, texto, profissional, null, null, albumTitulo, peso, comprimento, perimetro, null);
    }

    static RegistroInput momento(String texto) {
        return registro(HOJE, TipoRegistro.MOMENTO, texto, null, null, null, null, null);
    }

    @Test
    void registroDeHojeComTipoPassa() {
        assertThat(mensagens(momento("Sorriu"))).isEmpty();
        assertThat(mensagens(registro(HOJE, TipoRegistro.PESAGEM, null, null, null, 7.35, 66.5, 43.0))).isEmpty();
    }

    @Test
    void dataEObrigatoriaENaoPodeSerNoFuturo() {
        assertThat(mensagens(registro(null, TipoRegistro.MOMENTO, "x", null, null, null, null, null)))
                .containsExactly("Informe a data");
        assertThat(mensagens(registro(HOJE.plusDays(1), TipoRegistro.MOMENTO, "x", null, null, null, null, null)))
                .containsExactly("A data não pode ser no futuro");
    }

    @Test
    void tipoEObrigatorio() {
        assertThat(mensagens(registro(HOJE, null, "x", null, null, null, null, null)))
                .containsExactly("Informe o tipo do registro");
    }

    @Test
    void textoVaiAte3000CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(momento("  " + "t".repeat(3000) + "  "))).isEmpty();
        assertThat(momento(" Sorriu ").texto()).isEqualTo("Sorriu");
        assertThat(mensagens(momento("t".repeat(3001)))).containsExactly("O texto pode ter até 3000 caracteres");
    }

    @Test
    void profissionalVaiAte80CaracteresSemOsEspacosEmVolta() {
        RegistroInput longo = registro(HOJE, TipoRegistro.CONSULTA, null, "p".repeat(81), null, null, null, null);
        assertThat(mensagens(registro(HOJE, TipoRegistro.CONSULTA, null, "  " + "p".repeat(80) + "  ", null, null, null, null)))
                .isEmpty();
        assertThat(registro(HOJE, TipoRegistro.CONSULTA, null, " Dra. Ana ", null, null, null, null).profissional())
                .isEqualTo("Dra. Ana");
        assertThat(mensagens(longo)).containsExactly("O profissional ou local pode ter até 80 caracteres");
    }

    @Test
    void nomeDoMomentoVaiAte50CaracteresSemOsEspacosEmVolta() {
        assertThat(mensagens(registro(HOJE, TipoRegistro.MOMENTO, "x", null, "  " + "m".repeat(50) + "  ", null, null, null)))
                .isEmpty();
        assertThat(registro(HOJE, TipoRegistro.MOMENTO, "x", null, " Praia ", null, null, null).albumTitulo()).isEqualTo("Praia");
        assertThat(mensagens(registro(HOJE, TipoRegistro.MOMENTO, "x", null, "m".repeat(51), null, null, null)))
                .containsExactly("O nome do momento pode ter até 50 caracteres");
    }

    @Test
    void medidasForaDaFaixaSaoRecusadas() {
        assertThat(mensagens(registro(HOJE, TipoRegistro.PESAGEM, null, null, null, 7350.0, null, null)))
                .containsExactly("O peso deve estar em kg, por exemplo 7,35");
        assertThat(mensagens(registro(HOJE, TipoRegistro.PESAGEM, null, null, null, null, 665.0, null)))
                .containsExactly("O comprimento deve estar em cm, por exemplo 66,5");
        assertThat(mensagens(registro(HOJE, TipoRegistro.PESAGEM, null, null, null, null, null, 430.0)))
                .containsExactly("O perímetro cefálico deve estar em cm, por exemplo 43,0");
    }
}
