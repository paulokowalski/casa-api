package com.kowalski.casaapi.agenda;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

@Entity
@Getter
@Table(name = "google_conta")
public class ContaGoogle {

    static final int TAMANHO_ERRO = 300;

    @Id
    @Column(name = "pessoa_id")
    private Long pessoaId;

    @Column(name = "refresh_token_cifrado", nullable = false)
    private String refreshTokenCifrado;

    @Column(length = 200)
    private String email;

    @Column(name = "calendario_casa_id", length = 300)
    private String calendarioCasaId;

    @Column(name = "conectado_em", nullable = false)
    private Instant conectadoEm;

    @Column(name = "sincronizado_em")
    private Instant sincronizadoEm;

    @Column(length = TAMANHO_ERRO)
    private String erro;

    protected ContaGoogle() {
    }

    public ContaGoogle(Long pessoaId, String refreshTokenCifrado, String email, Instant agora) {
        this.pessoaId = pessoaId;
        this.refreshTokenCifrado = refreshTokenCifrado;
        this.email = email;
        this.conectadoEm = agora;
    }

    public void usarCalendarioCasa(String id) {
        this.calendarioCasaId = id;
    }

    public void sincronizou(Instant quando) {
        this.sincronizadoEm = quando;
        this.erro = null;
    }

    public void falhou(String mensagem) {
        this.erro = mensagem.length() > TAMANHO_ERRO ? mensagem.substring(0, TAMANHO_ERRO) : mensagem;
    }
}
