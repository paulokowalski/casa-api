package com.kowalski.casaapi.veiculo;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.veiculo.CuidadoDtos.CuidadoInput;
import com.kowalski.casaapi.veiculo.CuidadoDtos.ProximaVezInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Stream;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "monitoramento", name = "veiculo_cuidado")
public class Cuidado {

    static final int DIAS_DE_ANTECEDENCIA = 30;
    private static final int KM_DE_ANTECEDENCIA = 1_000;

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID veiculoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TipoDeCuidado tipo;

    @Column(length = 60)
    private String nome;

    private LocalDate proximaData;

    private Integer proximaKm;

    private LocalDate feitoEm;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static Cuidado novo(UUID veiculoId, CuidadoInput dados, Instant agora) {
        var cuidado = new Cuidado();
        cuidado.veiculoId = veiculoId;
        cuidado.criadoEm = agora;
        cuidado.alterar(dados, agora);
        return cuidado;
    }

    public void alterar(CuidadoInput dados, Instant agora) {
        var nomeLivre = nomeLimpo(dados.nome());
        Regra.exigir(dados.tipo() != TipoDeCuidado.OUTRO || nomeLivre != null, "Dê um nome ao cuidado");
        exigirKmSoNaRevisao(dados.tipo(), dados.proximaKm());
        Regra.exigir(dados.proximaData() != null || dados.proximaKm() != null, dados.tipo() == TipoDeCuidado.REVISAO
                ? "Informe a próxima data ou a próxima quilometragem" : "Informe a próxima data");
        tipo = dados.tipo();
        nome = nomeLivre;
        proximaData = dados.proximaData();
        proximaKm = dados.proximaKm();
        atualizadoEm = agora;
    }

    void concluir(ProximaVezInput proxima, LocalDate hoje, Quilometragem quilometragem, Instant agora) {
        exigirKmSoNaRevisao(tipo, proxima.proximaKm());
        Regra.exigir(proxima.proximaData() == null || proxima.proximaData().isAfter(hoje),
                "A próxima data precisa ser depois de hoje");
        quilometragem.ultimo().ifPresent(atual -> Regra.exigir(
                proxima.proximaKm() == null || proxima.proximaKm() > atual.getKm(),
                "A próxima quilometragem precisa ser maior que a atual (" + Quilometragem.emTexto(atual.getKm()) + ")"));
        feitoEm = hoje;
        proximaData = proxima.proximaData();
        proximaKm = proxima.proximaKm();
        atualizadoEm = agora;
    }

    public String titulo() {
        return nome == null ? tipo.getRotulo() : nome;
    }

    SituacaoDoCuidado situacao(LocalDate hoje, Quilometragem quilometragem) {
        var porData = situacaoPorData(hoje);
        var porKm = situacaoPorKm(hoje, quilometragem);
        return Stream.of(SituacaoDoCuidado.VENCIDO, SituacaoDoCuidado.PROXIMO, SituacaoDoCuidado.EM_DIA)
                .filter(situacao -> situacao == porData || situacao == porKm)
                .findFirst().orElse(SituacaoDoCuidado.SEM_PROXIMA);
    }

    SituacaoDoCuidado situacaoPorKm(LocalDate hoje, Quilometragem quilometragem) {
        if (proximaKm == null) return SituacaoDoCuidado.SEM_PROXIMA;
        if (quilometragem.ultimo().filter(atual -> atual.getKm() >= proximaKm).isPresent()) return SituacaoDoCuidado.VENCIDO;
        boolean faltaPouco = quilometragem.ultimo()
                .filter(atual -> proximaKm - atual.getKm() <= KM_DE_ANTECEDENCIA).isPresent();
        boolean chegaLogo = quilometragem.previsaoDe(proximaKm).filter(dia -> estaPerto(dia, hoje)).isPresent();
        return faltaPouco || chegaLogo ? SituacaoDoCuidado.PROXIMO : SituacaoDoCuidado.EM_DIA;
    }

    private SituacaoDoCuidado situacaoPorData(LocalDate hoje) {
        if (proximaData == null) return SituacaoDoCuidado.SEM_PROXIMA;
        if (proximaData.isBefore(hoje)) return SituacaoDoCuidado.VENCIDO;
        return estaPerto(proximaData, hoje) ? SituacaoDoCuidado.PROXIMO : SituacaoDoCuidado.EM_DIA;
    }

    private static boolean estaPerto(LocalDate dia, LocalDate hoje) {
        return !dia.isAfter(hoje.plusDays(DIAS_DE_ANTECEDENCIA));
    }

    private static void exigirKmSoNaRevisao(TipoDeCuidado tipo, Integer km) {
        Regra.exigir(km == null || tipo == TipoDeCuidado.REVISAO, "Só a revisão vence por quilometragem");
    }

    private static String nomeLimpo(String nome) {
        return nome == null || nome.isBlank() ? null : nome.strip().replaceAll("\\s+", " ");
    }

    @Override
    public boolean equals(Object outro) {
        return this == outro || outro instanceof Cuidado c && id != null && id.equals(c.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
