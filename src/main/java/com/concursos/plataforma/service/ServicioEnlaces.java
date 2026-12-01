package com.concursos.plataforma.service;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.EnlaceSeguro;
import com.concursos.plataforma.repository.EnlaceSeguroRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea y valida los enlaces de un solo uso que van por correo. Antes había tres sistemas parecidos
 * (confirmar correo, activar cuenta, recuperar contraseña); ahora todos pasan por aquí y se comportan igual:
 * token aleatorio de 256 bits, solo el hash en la base, vencimiento y un solo uso.
 */
@Service
@Transactional
public class ServicioEnlaces {

    private final EnlaceSeguroRepository enlaces;
    private final Clock reloj;

    public ServicioEnlaces(EnlaceSeguroRepository enlaces, Clock reloj) {
        this.enlaces = enlaces;
        this.reloj = reloj;
    }

    /** Genera un enlace nuevo del tipo pedido (anulando los anteriores del mismo tipo) y devuelve el token. */
    public String crear(AppUser usuario, EnlaceSeguro.Tipo tipo, Duration vigencia) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        enlaces.findByUsuarioAndTipoAndUsadoEnIsNull(usuario, tipo).forEach(anterior -> anterior.usar(ahora));
        String token = Tokens.nuevo();
        enlaces.save(new EnlaceSeguro(usuario, tipo, Tokens.hash(token), ahora.plus(vigencia)));
        return token;
    }

    /** Devuelve el enlace si existe, es de ese tipo y sigue vigente; si no, lanza el mensaje indicado. */
    @Transactional(readOnly = true)
    public EnlaceSeguro vigente(String token, EnlaceSeguro.Tipo tipo, String siVencio) {
        if (token == null || token.isBlank()) throw new IllegalArgumentException("El enlace no es válido");
        EnlaceSeguro enlace = enlaces.findByTokenHashAndTipo(Tokens.hash(token), tipo)
                .orElseThrow(() -> new IllegalArgumentException("El enlace no es válido o ya fue usado"));
        if (!enlace.vigente(LocalDateTime.now(reloj))) throw new IllegalArgumentException(siVencio);
        return enlace;
    }

    /** Valida y marca como usado en un solo paso. Devuelve la persona dueña del enlace. */
    public AppUser usar(String token, EnlaceSeguro.Tipo tipo, String siVencio) {
        EnlaceSeguro enlace = vigente(token, tipo, siVencio);
        enlace.usar(LocalDateTime.now(reloj));
        return enlace.getUsuario();
    }

    @Transactional(readOnly = true)
    public boolean tieneVigente(AppUser usuario, EnlaceSeguro.Tipo tipo) {
        return enlaces.existsByUsuarioAndTipoAndUsadoEnIsNullAndVenceEnAfter(usuario, tipo, LocalDateTime.now(reloj));
    }

    public void borrarDe(AppUser usuario) {
        enlaces.deleteByUsuario(usuario);
    }
}
