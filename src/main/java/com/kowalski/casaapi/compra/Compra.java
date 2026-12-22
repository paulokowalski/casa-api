package com.kowalski.casaapi.compra;

import com.kowalski.casaapi.comum.Competencias;
import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.comum.RegraDeNegocioException;
import com.kowalski.casaapi.categoria.Categorias;
import com.kowalski.casaapi.pessoa.Pessoa;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Entity
@Builder(access = AccessLevel.PACKAGE)
@Getter
@AllArgsConstructor(access = AccessLevel.PACKAGE)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Compra {

    private static final int ESCALA_DECIMAL = 2;
    public static final int MAXIMO_DE_PARCELAS = 120;
    private static final int MAXIMO_DE_MESES_ATE_A_FATURA = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "produto")
    private String nomeProduto;

    @Column(name = "valor")
    private BigDecimal valorProduto;

    @Column(name = "data_compra")
    private LocalDate dataCompra;

    @Column(name = "primeira_fatura")
    private LocalDate primeiraFatura;

    @Column(name = "numero_parcelas")
    private Integer numeroParcelas;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    @Column(name = "criado_em")
    private LocalDateTime dataCadastro;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cadastrada_por_id")
    private Pessoa cadastradaPor;

    @Column(name = "divisao_id")
    private UUID divisaoId;

    @OneToMany(mappedBy = "compra", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private List<CompraParcela> parcelas;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cartao_id", nullable = false)
    private TipoLancamento tipoLancamento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categorias categoria;

    public String nomeDoCartao() {
        return tipoLancamento.getNome();
    }

    public List<CompraParcela> getParcelas() {
        return parcelas == null ? List.of() : Collections.unmodifiableList(parcelas);
    }

    public YearMonth getPrimeiraFatura() {
        return faturaGuardadaOuMesSeguinte(primeiraFatura, dataCompra);
    }

    static YearMonth faturaGuardadaOuMesSeguinte(LocalDate guardada, LocalDate dataCompra) {
        return guardada != null ? YearMonth.from(guardada) : YearMonth.from(dataCompra).plusMonths(1);
    }

    public boolean foiCadastradaPor(Long pessoaId) {
        return cadastradaPor != null && cadastradaPor.getId().equals(pessoaId);
    }

    public String nomeDaPessoa() {
        return pessoa.getNome().toUpperCase(Locale.ROOT);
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
        Regra.exigir(dados.numeroParcelas() != null && dados.numeroParcelas() >= 1 && dados.numeroParcelas() <= MAXIMO_DE_PARCELAS,
                "O número de parcelas deve ser de 1 a " + MAXIMO_DE_PARCELAS);
        conferirValorTravadoDoCancelamento(dados);
        this.primeiraFatura = primeiraFaturaCom(dados).atDay(1);
        this.nomeProduto = dados.nomeProduto().toUpperCase(Locale.ROOT);
        this.tipoLancamento = dados.cartao();
        this.categoria = dados.categoria();
        this.valorProduto = dados.valorProduto();
        this.pessoa = dados.pessoa();
        this.dataCompra = dados.dataCompra();
        this.numeroParcelas = dados.numeroParcelas();
        gerarParcelas();
    }

    private YearMonth primeiraFaturaCom(DadosDaCompra novos) {
        YearMonth informada = novos.primeiraFatura();
        if (informada == null) {
            return mantemDataECartao(novos) ? getPrimeiraFatura() : novos.cartao().primeiraFaturaDe(novos.dataCompra());
        }
        Regra.exigir(mantemDataEFatura(novos) || cabeNoIntervalo(informada, YearMonth.from(novos.dataCompra())),
                "A fatura deve ser do mês da compra até " + MAXIMO_DE_MESES_ATE_A_FATURA + " meses depois");
        return informada;
    }

    private boolean mantemDataECartao(DadosDaCompra novos) {
        return novos.dataCompra().equals(dataCompra) && novos.cartao().getId().equals(tipoLancamento.getId());
    }

    private boolean mantemDataEFatura(DadosDaCompra novos) {
        return novos.dataCompra().equals(dataCompra) && novos.primeiraFatura().equals(getPrimeiraFatura());
    }

    private static boolean cabeNoIntervalo(YearMonth fatura, YearMonth mesDaCompra) {
        return !fatura.isBefore(mesDaCompra) && !fatura.isAfter(mesDaCompra.plusMonths(MAXIMO_DE_MESES_ATE_A_FATURA));
    }

    /**
     * Numa compra cancelada, o valor, as parcelas e a marcação só mudam juntos e de três jeitos: edição comum (mesma
     * marcação, mesmo valor e mesmas parcelas), reversão (sem marcação, com o valor e as parcelas originais) ou novo
     * cancelamento (nova marcação sobre o mesmo original, com o valor das parcelas pagas). Assim não dá para tirar ou
     * trocar a marcação mantendo o valor e, na edição seguinte, mudar o valor.
     */
    private void conferirValorTravadoDoCancelamento(DadosDaCompra novos) {
        var cancelamento = MarcacaoDeCancelamento.ler(nomeProduto);
        if (cancelamento.isEmpty()) return;
        var atual = cancelamento.get();
        BigDecimal original = atual.valorOriginal(valorProduto, numeroParcelas);
        var nova = MarcacaoDeCancelamento.ler(novos.nomeProduto());
        // A marcação nova fala do mesmo original: mesmo total, parcelas pagas dentro dele e o mesmo valor guardado.
        // Sem o valor guardado só vale se a atual também não tinha (marcação antiga); senão, bastaria tirar o
        // "DE x" para o original passar a ser recalculado pela parcela na edição seguinte.
        boolean mesmoOriginal = nova
                .map(n -> n.totalOriginal() == atual.totalOriginal()
                        && n.pagas() >= 1 && n.pagas() <= n.totalOriginal()
                        && n.valorOriginalGuardado()
                                .map(v -> v.compareTo(original) == 0)
                                .orElse(atual.valorOriginalGuardado().isEmpty()))
                .orElse(false);
        boolean edicaoComum = mesmoOriginal
                && nova.get().pagas() == atual.pagas()
                && novos.numeroParcelas().equals(numeroParcelas)
                && novos.valorProduto().compareTo(valorProduto) == 0;
        boolean reverte = nova.isEmpty()
                && novos.numeroParcelas().equals(atual.totalOriginal())
                && novos.valorProduto().compareTo(original) == 0;
        boolean cancelaDeNovo = mesmoOriginal
                && nova.get().valorOriginalGuardado().isPresent()
                && novos.numeroParcelas().equals(nova.get().pagas())
                && novos.valorProduto().compareTo(
                        MarcacaoDeCancelamento.valorDasPrimeiras(original, atual.totalOriginal(), nova.get().pagas())) == 0;
        if (!edicaoComum && !reverte && !cancelaDeNovo)
            throw new RegraDeNegocioException("O valor de uma compra cancelada não pode ser mudado; reverta o cancelamento para editar o valor");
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
                    .dataParcela(Competencias.vencimento(primeiraFatura.plusMonths(numero - 1L), dataCompra.getDayOfMonth()))
                    .build());
        }
    }

    /** Valor de cada parcela a partir da segunda; os centavos que sobram da divisão ficam na primeira. */
    BigDecimal valorDaParcelaSemSobra() {
        return valorProduto.divide(BigDecimal.valueOf(numeroParcelas), ESCALA_DECIMAL, RoundingMode.DOWN);
    }
}
