package com.kowalski.casaapi.pessoa;

import com.kowalski.casaapi.comum.Regra;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Getter @Setter
public class Pessoa {

    private static final BigDecimal TARIFA_MAXIMA = new BigDecimal("100");

    public static final int TAMANHO_MINIMO_SENHA = 8;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    private String email;

    @JsonIgnore
    @Column(name = "senha_hash", length = 100)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Setter(AccessLevel.NONE)
    private Papel papel = Papel.USUARIO;

    @Column(nullable = false)
    @Setter(AccessLevel.NONE)
    private boolean ativo = true;

    @Column(precision = 12, scale = 2)
    @Setter(AccessLevel.NONE)
    private BigDecimal renda;

    @Column(name = "orcamento_cartao", precision = 12, scale = 2)
    @Setter(AccessLevel.NONE)
    private BigDecimal orcamentoCartao;

    @Column(name = "telegram_chat_id", length = 32)
    @Setter(AccessLevel.NONE)
    private String telegramChatId;

    @Column(name = "tarifa_energia", precision = 6, scale = 4)
    @Setter(AccessLevel.NONE)
    private BigDecimal tarifaEnergia;

    public void definirPapel(Papel novo) {
        Regra.exigirInformado(novo, "O papel é obrigatório");
        this.papel = novo;
    }

    public void ativar() {
        this.ativo = true;
    }

    public void desativar() {
        this.ativo = false;
    }

    public boolean isTemAcesso() {
        return senhaHash != null;
    }

    public boolean ehAdmin() {
        return papel == Papel.ADMIN;
    }

    public void alterarDados(String nome, String email) {
        Regra.exigirTexto(nome, "O nome é obrigatório");
        Regra.exigirTexto(email, "O e-mail é obrigatório");
        this.nome = nome.trim();
        this.email = email.trim();
    }

    public void definirRenda(BigDecimal valor) {
        this.renda = positivoOuNulo(valor);
    }

    public void definirOrcamentoCartao(BigDecimal valor) {
        this.orcamentoCartao = positivoOuNulo(valor);
    }

    public void definirTelegram(String telegramChatId) {
        String chat = telegramChatId == null || telegramChatId.isBlank() ? null : telegramChatId.strip();
        Regra.exigir(chat == null || chat.matches("-?\\d{1,20}"), "O chat do Telegram é um número (ex.: 123456789)");
        this.telegramChatId = chat;
    }

    /** Vazio ou zero apaga; o resto é arredondado para 4 casas e precisa ficar entre 0 e 100 (exclusive). */
    public void definirTarifaEnergia(BigDecimal reaisPorKwh) {
        if (reaisPorKwh == null || reaisPorKwh.signum() == 0) {
            this.tarifaEnergia = null;
            return;
        }
        // confere depois de arredondar: 99,99995 vira 100,0000 e não cabe no numeric(6,4)
        BigDecimal tarifa = reaisPorKwh.setScale(4, RoundingMode.HALF_UP);
        Regra.exigir(tarifa.signum() > 0 && tarifa.compareTo(TARIFA_MAXIMA) < 0,
                "A tarifa é o valor de 1 kWh em reais (ex.: 0,95)");
        this.tarifaEnergia = tarifa;
    }

    private static BigDecimal positivoOuNulo(BigDecimal valor) {
        return valor == null || valor.signum() <= 0 ? null : valor;
    }

    public void definirSenha(String novaSenha, PasswordEncoder encoder) {
        Regra.exigir(novaSenha != null && novaSenha.length() >= TAMANHO_MINIMO_SENHA,
                "A senha precisa ter pelo menos " + TAMANHO_MINIMO_SENHA + " caracteres.");
        this.senhaHash = encoder.encode(novaSenha);
    }
}
