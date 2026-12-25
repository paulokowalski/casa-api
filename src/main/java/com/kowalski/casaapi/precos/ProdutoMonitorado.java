package com.kowalski.casaapi.precos;

import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.precos.PrecosDtos.ProdutoInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(schema = "precos", name = "produto")
public class ProdutoMonitorado {

    static final int QUEDA_PADRAO = 10;
    private static final String PALAVRAS_PROIBIDAS = "Palavras proibidas";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nome;

    @Column(nullable = false)
    private boolean ativo;

    @Column(nullable = false, length = 120)
    private String termoBusca;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private List<String> deveConter = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private List<String> naoConter = new ArrayList<>();

    @Column(precision = 12, scale = 2)
    private BigDecimal precoAlvo;

    @Column(precision = 12, scale = 2)
    private BigDecimal precoMinimo;

    @Column(nullable = false)
    private short quedaPct;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    public static ProdutoMonitorado novo(ProdutoInput dados, Instant agora) {
        var produto = new ProdutoMonitorado();
        produto.criadoEm = agora;
        produto.aplicar(dados, agora);
        return produto;
    }

    public void atualizar(ProdutoInput dados, Instant agora) {
        aplicar(dados, agora);
    }

    boolean buscaIgualA(ProdutoInput dados) {
        var outro = novo(dados, atualizadoEm);
        return termoBusca.equals(outro.termoBusca) && deveConter.equals(outro.deveConter)
                && naoConter.equals(outro.naoConter)
                && Objects.compare(precoMinimo, outro.precoMinimo, Comparator.nullsFirst(Comparator.naturalOrder())) == 0;
    }

    boolean usaNaBusca(String palavra) {
        return Stream.concat(Stream.of(termoBusca), deveConter.stream())
                .anyMatch(termo -> FiltroDeTitulo.normalizarTitulo(termo).contains(palavra));
    }

    void proibir(String palavra, Instant agora) {
        naoConter = new ArrayList<>(FiltroDeTitulo.termos(
                Stream.concat(naoConter.stream(), Stream.of(palavra)).toList(), PALAVRAS_PROIBIDAS));
        atualizadoEm = agora;
    }

    void definirAtivo(boolean ativo, Instant agora) {
        this.ativo = ativo;
        atualizadoEm = agora;
    }

    private void aplicar(ProdutoInput dados, Instant agora) {
        nome = dados.nome().strip().replaceAll("\\s+", " ");
        ativo = dados.ativo() == null || dados.ativo();
        termoBusca = dados.termoBusca().strip().replaceAll("\\s+", " ");
        deveConter = new ArrayList<>(FiltroDeTitulo.termos(dados.deveConter(), "Palavras obrigatórias"));
        naoConter = new ArrayList<>(FiltroDeTitulo.termos(dados.naoConter(), PALAVRAS_PROIBIDAS));
        precoAlvo = dados.precoAlvo();
        precoMinimo = dados.precoMinimo();
        quedaPct = (short) Objects.requireNonNullElse(dados.quedaPct(), QUEDA_PADRAO).intValue();
        if (precoAlvo != null && precoMinimo != null && precoMinimo.compareTo(precoAlvo) >= 0) {
            throw new RegraDeNegocioException("O preço mínimo (que descarta anúncios suspeitos) precisa ser menor que o preço-alvo");
        }
        atualizadoEm = agora;
    }

    public List<String> getDeveConter() {
        return List.copyOf(deveConter);
    }

    public List<String> getNaoConter() {
        return List.copyOf(naoConter);
    }

    @Override
    public boolean equals(Object outro) {
        return this == outro || outro instanceof ProdutoMonitorado p && id != null && id.equals(p.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
