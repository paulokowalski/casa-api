package com.kowalski.casaapi.agenda;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class CofreDeTokens {

    static final int TAMANHO_CHAVE = 32;
    private static final int TAMANHO_IV = 12;
    private static final int BITS_TAG = 128;
    private static final String ALGORITMO = "AES/GCM/NoPadding";

    private final GoogleProperties props;
    private final SecureRandom aleatorio = new SecureRandom();

    public CofreDeTokens(GoogleProperties props) {
        this.props = props;
    }

    public String cifrar(String texto) {
        try {
            byte[] iv = new byte[TAMANHO_IV];
            aleatorio.nextBytes(iv);
            Cipher c = Cipher.getInstance(ALGORITMO);
            c.init(Cipher.ENCRYPT_MODE, chave(), new GCMParameterSpec(BITS_TAG, iv));
            byte[] cifrado = c.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível cifrar o acesso ao Google", e);
        }
    }

    public String decifrar(String guardado) {
        try {
            byte[] tudo = Base64.getDecoder().decode(guardado);
            Cipher c = Cipher.getInstance(ALGORITMO);
            c.init(Cipher.DECRYPT_MODE, chave(), new GCMParameterSpec(BITS_TAG, tudo, 0, TAMANHO_IV));
            return new String(c.doFinal(tudo, TAMANHO_IV, tudo.length - TAMANHO_IV), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Não foi possível abrir o acesso ao Google guardado (a chave mudou?)", e);
        }
    }

    private SecretKeySpec chave() {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(props.chaveTokens().strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("GOOGLE_CHAVE_TOKENS precisa ser base64 de 32 bytes");
        }
        if (bytes.length != TAMANHO_CHAVE) throw new IllegalStateException("GOOGLE_CHAVE_TOKENS precisa ter 32 bytes (base64)");
        return new SecretKeySpec(bytes, "AES");
    }
}
