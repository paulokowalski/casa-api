package com.kowalski.casaapi.conta;

import com.kowalski.casaapi.comum.Regra;
import com.kowalski.casaapi.categoria.Categorias;
import com.kowalski.casaapi.pessoa.Pessoa;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

import static com.kowalski.casaapi.comum.Competencias.SEM_FIM;
import static com.kowalski.casaapi.comum.Competencias.mesesEntre;
import static com.kowalski.casaapi.comum.Competencias.vencimento;

@Entity
@Table(name = "conta")
@Getter
public class Conta {

    static final int TAMANHO_MAXIMO_DESCRICAO = 120;
    static final String VALOR_MAIOR_QUE_ZERO = "O valor deve ser maior que zero";
    private static final DateTimeFormatter MES_ANO = DateTimeFormatter.ofPattern("MM/yyyy");

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categorias categoria;

    @Column(nullable = false, length = 120)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoConta tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "dia_vencimento", nullable = false)
    private Integer diaVencimento;

    @Column(name = "competencia_inicio", nullable = false)
    private LocalDate competenciaInicio;

    @Column(name = "competencia_fim")
    private LocalDate competenciaFim;

    @Column(name = "parcela_inicial")
    private Integer parcelaInicial;

    @Column(name = "total_parcelas")
    private Integer totalParcelas;

    @Column(name = "juros_mes", precision = 7, scale = 4)
    private BigDecimal jurosMes;

    @Column(name = "parcelas_antecipadas", nullable = false)
    private int parcelasAntecipadas;

    @Column(name = "valor_variavel", nullable = false)
    private boolean valorVariavel;

    @Column(name = "debito_automatico", nullable = false)
    private boolean debitoAutomatico;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime dataCadastro;

    public static Conta nova(DadosDaConta dados, LocalDateTime agora) {
        Conta conta = new Conta();
        conta.alterar(dados);
        conta.dataCadastro = agora;
        return conta;
    }

    public void alterar(DadosDaConta dados) {
        dados.exigirValidos();
        PeriodoDaConta periodo = switch (dados.tipo()) {
            case PARCELADA -> manterEncerramento(PeriodoDaConta.parcelado(dados, parcelasAntecipadas), dados.inicio());
            case UNICA -> PeriodoDaConta.unico(dados);
            case RECORRENTE -> PeriodoDaConta.recorrente(dados);
        };

        this.descricao = dados.descricao().trim();
        this.tipo = dados.tipo();
        this.valor = dados.valor();
        this.diaVencimento = dados.diaVencimento();
        this.competenciaInicio = dados.inicio();
        this.competenciaFim = periodo.fim();
        this.parcelaInicial = periodo.parcelaInicial();
        this.totalParcelas = periodo.totalParcelas();
        this.jurosMes = dados.jurosMes();
        if (dados.tipo() != TipoConta.PARCELADA) this.parcelasAntecipadas = 0;
        this.valorVariavel = dados.valorVariavel();
        this.debitoAutomatico = dados.debitoAutomatico();
    }

    public void vincular(Pessoa dono, Categorias categoria) {
        this.pessoa = Objects.requireNonNull(dono);
        this.categoria = categoria;
    }

    public LocalDate fimOuSemFim() {
        return competenciaFim != null ? competenciaFim : SEM_FIM;
    }

    public boolean ativaEm(LocalDate mes) {
        return competenciaFim == null || !competenciaFim.isBefore(mes);
    }

    public boolean apagadaPorInteiroAoExcluirDesde(LocalDate aPartirDe) {
        return aPartirDe == null || !aPartirDe.isAfter(competenciaInicio);
    }

    public void encerrarAntesDe(LocalDate aPartirDe) {
        LocalDate novoFim = aPartirDe.minusMonths(1);
        if (competenciaFim == null || competenciaFim.isAfter(novoFim)) {
            competenciaFim = novoFim;
        }
    }

    public int parcelaNoMes(LocalDate competencia) {
        return parcelaInicial + (int) mesesEntre(competenciaInicio, competencia);
    }

    public SituacaoDasParcelas situacaoEm(LocalDate mesAtual) {
        if (tipo != TipoConta.PARCELADA) return SituacaoDasParcelas.NAO_PARCELADA;
        if (mesAtual.isBefore(competenciaInicio)) {
            return SituacaoDasParcelas.de(null, ultimaParcelaCobrada() - parcelaInicial + 1, valor);
        }
        if (ativaEm(mesAtual)) {
            int atual = parcelaNoMes(mesAtual);
            return SituacaoDasParcelas.de(atual, ultimaParcelaCobrada() - atual, valor);
        }
        return SituacaoDasParcelas.de(null, 0, valor);
    }

    public int parcelasAntecipaveisEm(LocalDate mesAtual) {
        if (tipo != TipoConta.PARCELADA || foiEncerradaAntesDoFim()) return 0;
        LocalDate depoisDoAtual = mesAtual.plusMonths(1);
        LocalDate depoisDoInicio = competenciaInicio.plusMonths(1);
        LocalDate primeira = depoisDoAtual.isAfter(depoisDoInicio) ? depoisDoAtual : depoisDoInicio;
        return competenciaFim.isBefore(primeira) ? 0 : (int) mesesEntre(primeira, competenciaFim) + 1;
    }

    public void anteciparUltimas(int quantidade, LocalDate mesAtual) {
        Regra.exigir(tipo == TipoConta.PARCELADA, "Só dá para antecipar parcelas de uma conta parcelada");
        int maximo = parcelasAntecipaveisEm(mesAtual);
        Regra.exigir(maximo > 0, "Não há parcelas futuras para antecipar");
        Regra.exigir(quantidade >= 1 && quantidade <= maximo, "Dá para antecipar de 1 a " + maximo + " parcelas");
        parcelasAntecipadas += quantidade;
        competenciaFim = competenciaFim.minusMonths(quantidade);
    }

    public void desfazerAntecipacao() {
        Regra.exigir(parcelasAntecipadas > 0, "Esta conta não tem parcelas antecipadas");
        if (!foiEncerradaAntesDoFim()) competenciaFim = competenciaFim.plusMonths(parcelasAntecipadas);
        parcelasAntecipadas = 0;
    }

    public int ultimaParcelaCobrada() {
        return parcelaNoMes(competenciaFim);
    }

    private boolean foiEncerradaAntesDoFim() {
        return ultimaParcelaCobrada() < totalParcelas - parcelasAntecipadas;
    }

    public boolean ultimaParcelaEm(LocalDate competencia) {
        return tipo == TipoConta.PARCELADA && competencia.equals(competenciaFim);
    }

    public ContaLancamento lancamentoDe(LocalDate competencia, BigDecimal ultimoValorReal) {
        Integer parcela = tipo == TipoConta.PARCELADA ? parcelaNoMes(competencia) : null;
        BigDecimal valorDoMes = valorVariavel ? Objects.requireNonNullElse(ultimoValorReal, valor) : valor;
        return ContaLancamento.doMes(this, competencia, vencimento(competencia, diaVencimento), parcela, valorDoMes, valorVariavel);
    }

    private PeriodoDaConta manterEncerramento(PeriodoDaConta novo, LocalDate novoInicio) {
        if (tipo != TipoConta.PARCELADA || competenciaFim == null || !foiEncerradaAntesDoFim()) return novo;
        if (!competenciaFim.isBefore(novo.fim())) return novo;
        Regra.exigir(!competenciaFim.isBefore(novoInicio),
                "Esta conta foi encerrada em " + MES_ANO.format(competenciaFim) + ": o primeiro mês não pode ser depois disso");
        return new PeriodoDaConta(competenciaFim, novo.parcelaInicial(), novo.totalParcelas());
    }
}
