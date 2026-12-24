package com.kowalski.casaapi.geracao;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SistemaSolarTest {

    static final LocalDate HOJE = LocalDate.of(2026, 12, 23);

    @Test
    void guardaOCustoComDuasCasasEAData() {
        SistemaSolar s = SistemaSolar.novo();

        s.definir(new BigDecimal("25000.456"), LocalDate.of(2025, 11, 10), HOJE);

        assertThat(s.getCusto()).isEqualByComparingTo("25000.46");
        assertThat(s.getInstaladoEm()).isEqualTo(LocalDate.of(2025, 11, 10));
    }

    @Test
    void custoZeroRecusa() {
        assertThatThrownBy(() -> SistemaSolar.novo().definir(BigDecimal.ZERO, null, HOJE))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O custo do sistema precisa ser maior que zero");
    }

    @Test
    void custoNegativoRecusa() {
        assertThatThrownBy(() -> SistemaSolar.novo().definir(new BigDecimal("-1"), null, HOJE))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O custo do sistema precisa ser maior que zero");
    }

    @Test
    void custoAcimaDoMaximoRecusa() {
        assertThatThrownBy(() -> SistemaSolar.novo().definir(new BigDecimal("10000000000"), null, HOJE))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O custo do sistema passa do máximo de 9999999999.99");
    }

    @Test
    void custoNoMaximoPode() {
        SistemaSolar s = SistemaSolar.novo();

        s.definir(new BigDecimal("9999999999.99"), null, HOJE);

        assertThat(s.getCusto()).isEqualByComparingTo("9999999999.99");
    }

    @Test
    void dataNoFuturoRecusa() {
        assertThatThrownBy(() -> SistemaSolar.novo().definir(null, HOJE.plusDays(1), HOJE))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data da instalação não pode ser no futuro");
    }

    @Test
    void hojePode() {
        SistemaSolar s = SistemaSolar.novo();

        s.definir(null, HOJE, HOJE);

        assertThat(s.getInstaladoEm()).isEqualTo(HOJE);
    }

    @Test
    void vazioApaga() {
        SistemaSolar s = SistemaSolar.novo();
        s.definir(BigDecimal.TEN, HOJE, HOJE);

        s.definir(null, null, HOJE);

        assertThat(s.getCusto()).isNull();
        assertThat(s.getInstaladoEm()).isNull();
    }

    @Test
    void dataAntesDe2000Recusa() {
        assertThatThrownBy(() -> SistemaSolar.novo().definir(null, LocalDate.of(1999, 12, 31), HOJE))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data da instalação precisa ser a partir de 2000");
    }

    @Test
    void anoDigitadoComDoisDigitosRecusa() {
        assertThatThrownBy(() -> SistemaSolar.novo().definir(null, LocalDate.of(25, 11, 10), HOJE))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data da instalação precisa ser a partir de 2000");
    }

    @Test
    void primeiroDiaDe2000Pode() {
        SistemaSolar s = SistemaSolar.novo();

        s.definir(null, LocalDate.of(2000, 1, 1), HOJE);

        assertThat(s.getInstaladoEm()).isEqualTo(LocalDate.of(2000, 1, 1));
    }
}
