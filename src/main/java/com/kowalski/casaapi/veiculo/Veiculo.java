package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.veiculo.VeiculoDtos.ConsultaFipe;
import com.kowalski.casaapi.veiculo.VeiculoDtos.FichaTecnica;
import com.kowalski.casaapi.veiculo.VeiculoDtos.VeiculoInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.Optional;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "monitoramento", name = "veiculo")
public class Veiculo {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, length = 60)
    private String apelido;

    @Column(nullable = false, length = 8)
    private String codigoFipe;

    @Column(nullable = false, length = 10)
    private String anoModelo;

    @Column(nullable = false, length = 80)
    private String marca;

    @Column(nullable = false, length = 150)
    private String modelo;

    @Column(nullable = false)
    private short ano;

    @Column(nullable = false, length = 30)
    private String combustivel;

    @Column(length = 7)
    private String placa;

    @Column(length = 30)
    private String cor;

    @Column(length = 60)
    private String motor;

    private Short potenciaCv;

    @Column(length = 30)
    private String cambio;

    @Column(precision = 4, scale = 1)
    private BigDecimal consumoCidade;

    @Column(precision = 4, scale = 1)
    private BigDecimal consumoEstrada;

    @Column(length = 500)
    private String observacoes;

    @Column(length = 500)
    private String manualUrl;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static Veiculo novo(VeiculoInput dados, ConsultaFipe fipe, Instant agora) {
        var veiculo = new Veiculo();
        veiculo.criadoEm = agora;
        veiculo.identificar(fipe);
        veiculo.atualizar(dados, agora);
        return veiculo;
    }

    public boolean mudaIdentificacao(VeiculoInput dados) {
        return !codigoFipe.equals(dados.codigoFipe()) || !anoModelo.equals(dados.anoModelo());
    }

    public void identificar(ConsultaFipe fipe) {
        codigoFipe = fipe.codigoFipe();
        anoModelo = fipe.anoModelo();
        marca = fipe.marca();
        modelo = fipe.modelo();
        ano = (short) fipe.ano();
        combustivel = fipe.combustivel();
    }

    public void atualizar(VeiculoInput dados, Instant agora) {
        if (mudaIdentificacao(dados)) {
            throw new IllegalStateException("Troca de carro sem consultar a tabela FIPE");
        }
        apelido = textoObrigatorio(dados.apelido());
        aplicar(Objects.requireNonNullElse(dados.ficha(), FichaTecnica.VAZIA));
        atualizadoEm = agora;
    }

    private void aplicar(FichaTecnica ficha) {
        placa = placa(ficha.placa());
        cor = texto(ficha.cor()).orElse(null);
        motor = texto(ficha.motor()).orElse(null);
        potenciaCv = ficha.potenciaCv() == null ? null : ficha.potenciaCv().shortValue();
        cambio = texto(ficha.cambio()).orElse(null);
        consumoCidade = ficha.consumoCidade();
        consumoEstrada = ficha.consumoEstrada();
        observacoes = texto(ficha.observacoes()).orElse(null);
        manualUrl = ficha.manualUrl();
    }

    private static String placa(String valor) {
        return texto(valor).map(limpo -> limpo.replace("-", "").toUpperCase(Locale.ROOT)).orElse(null);
    }

    private static String textoObrigatorio(String valor) {
        return texto(valor).orElseThrow(() -> new RegraDeNegocioException("Informe um nome para o carro"));
    }

    private static Optional<String> texto(String valor) {
        if (valor == null || valor.isBlank()) return Optional.empty();
        return Optional.of(valor.strip().replaceAll("\\s+", " "));
    }

    @Override
    public boolean equals(Object outro) {
        return this == outro || outro instanceof Veiculo v && id != null && id.equals(v.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
