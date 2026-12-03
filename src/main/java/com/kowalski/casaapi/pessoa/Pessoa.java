package com.kowalski.casaapi.pessoa;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.Assert;

import java.math.BigDecimal;

@Entity
@Getter @Setter
public class Pessoa {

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
    private Papel papel = Papel.USUARIO;

    @Column(nullable = false)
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

    @Column(name = "dia_vencimento_fatura")
    @Setter(AccessLevel.NONE)
    private Integer diaVencimentoFatura;

    public boolean isTemAcesso() {
        return senhaHash != null;
    }

    public boolean ehAdmin() {
        return papel == Papel.ADMIN;
    }

    public void alterarDados(String nome, String email) {
        Assert.hasText(nome, "O nome é obrigatório");
        Assert.hasText(email, "O e-mail é obrigatório");
        this.nome = nome.trim();
        this.email = email.trim();
    }

    public void definirRenda(BigDecimal valor) {
        this.renda = positivoOuNulo(valor);
    }

    public void definirOrcamentoCartao(BigDecimal valor) {
        this.orcamentoCartao = positivoOuNulo(valor);
    }

    public void definirAgenda(String telegramChatId, Integer diaVencimentoFatura) {
        String chat = telegramChatId == null || telegramChatId.isBlank() ? null : telegramChatId.strip();
        Assert.isTrue(chat == null || chat.matches("-?\\d{1,20}"), "O chat do Telegram é um número (ex.: 123456789)");
        Assert.isTrue(diaVencimentoFatura == null || (diaVencimentoFatura >= 1 && diaVencimentoFatura <= 31),
                "O dia de vencimento da fatura vai de 1 a 31");
        this.telegramChatId = chat;
        this.diaVencimentoFatura = diaVencimentoFatura;
    }

    private static BigDecimal positivoOuNulo(BigDecimal valor) {
        return valor == null || valor.signum() <= 0 ? null : valor;
    }

    public void definirSenha(String novaSenha, PasswordEncoder encoder) {
        Assert.isTrue(novaSenha != null && novaSenha.length() >= TAMANHO_MINIMO_SENHA,
                "A senha precisa ter pelo menos " + TAMANHO_MINIMO_SENHA + " caracteres.");
        this.senhaHash = encoder.encode(novaSenha);
    }

    public void tornarAdmin() {
        this.papel = Papel.ADMIN;
        this.ativo = true;
    }
}
