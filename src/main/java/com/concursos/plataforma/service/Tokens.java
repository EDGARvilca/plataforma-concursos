package com.concursos.plataforma.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Utilidades para los tokens de los enlaces que se mandan por correo. */
public final class Tokens {

    private static final SecureRandom AZAR = new SecureRandom();

    private Tokens() {
    }

    /** Token aleatorio de 256 bits, seguro para ir en una URL. */
    public static String nuevo() {
        byte[] bytes = new byte[32];
        AZAR.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Hash SHA-256 en hexadecimal: es lo único que guardo en la base. */
    public static String hash(String token) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException imposible) {
            throw new IllegalStateException("SHA-256 no está disponible", imposible);
        }
    }

    /** Número aleatorio entre 0 (incluido) y el límite (excluido), con la misma fuente segura. */
    static int azar(int limite) {
        return AZAR.nextInt(limite);
    }
}
