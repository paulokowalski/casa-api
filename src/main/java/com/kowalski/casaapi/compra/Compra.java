package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.categoria.Categorias;
import com.kowalski.casaapi.pessoa.Pessoa;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Entity
@Builder
@Getter @Setter
@AllArgsConstructor
@RequiredArgsConstructor
public class Compra {

    private static final int ESCALA_DECIMAL = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "produto")
    private String nomeProduto;

    @Column(name = "valor")
    private BigDecimal valorProduto;

    @Column(name = "data_compra")
    private LocalDate dataCompra;

    @Column(name = "numero_parcelas")
    private Integer numeroParcelas;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    @Column(name = "criado_em")
    private LocalDateTime dataCadastro;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cadastrada_por_id")
    private Pessoa cadastradaPor;

    @Column(name = "divisao_id")
    private UUID divisaoId;

    @JsonIgnore
    @OneToMany(mappedBy = "compra", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<CompraParcela> parcelas;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cartao_id", nullable = false)
    private TipoLancamento tipoLancamento;

    @JsonIgnore
    @ManyToOne(optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categorias categoria;

    public String nomeDoCartao() {
        return tipoLancamento.getNome();
    }

    public boolean foiCadastradaPor(Long pessoaId) {
        return cadastradaPor != null && cadastradaPor.getId().equals(pessoaId);
    }

    public String nomeDaPessoa() {
        return pessoa.getNome().toUpperCase();
    }

    public static Compra nova(DadosDaCompra dados, LocalDateTime agora, Pessoa cadastradaPor, UUID divisaoId) {
        Compra compra = new Compra();
        compra.dataCadastro = agora;
        compra.cadastradaPor = cadastradaPor;
        compra.divisaoId = divisaoId;
        compra.alterar(dados);
        return compra;
    }

    public void alterar(DadosDaCompra dados) {
        this.nomeProduto = dados.nomeProduto().toUpperCase();
        this.tipoLancamento = dados.cartao();
        this.categoria = dados.categoria();
        this.valorProduto = dados.valorProduto();
        this.pessoa = dados.pessoa();
        this.dataCompra = dados.dataCompra();
        this.numeroParcelas = dados.numeroParcelas();
        gerarParcelas();
    }

    private void gerarParcelas() {
        if (parcelas == null) parcelas = new ArrayList<>();
        parcelas.clear();
        BigDecimal valorParcela = valorDaParcelaSemSobra();
        BigDecimal valorDaPrimeira = valorProduto.subtract(valorParcela.multiply(BigDecimal.valueOf(numeroParcelas))).add(valorParcela);
        for (int numero = 1; numero <= numeroParcelas; numero++) {
            parcelas.add(CompraParcela.builder()
                    .compra(this)
                    .numeroParcela(numero)
                    .valorParcela(numero == 1 ? valorDaPrimeira : valorParcela)
                    .dataParcela(dataCompra.plusMonths(numero))
                    .build());
        }
    }

    /** Valor de cada parcela a partir da segunda; os centavos que sobram da divisão ficam na primeira. */
    BigDecimal valorDaParcelaSemSobra() {
        return valorProduto.divide(BigDecimal.valueOf(numeroParcelas), ESCALA_DECIMAL, RoundingMode.DOWN);
    }
}
