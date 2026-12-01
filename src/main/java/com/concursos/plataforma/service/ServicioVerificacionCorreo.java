package com.concursos.plataforma.service;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.VerificacionCorreo;
import com.concursos.plataforma.repository.AppUserRepository;
import com.concursos.plataforma.repository.PasswordResetTokenRepository;
import com.concursos.plataforma.repository.VerificacionCorreoRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Confirmación de correo para las cuentas que se crean solas con un código de invitación. */
@Service
@Transactional
public class ServicioVerificacionCorreo {

    static final Duration VIGENCIA = Duration.ofHours(48);

    private final VerificacionCorreoRepository verificaciones;
    private final AppUserRepository usuarios;
    private final PasswordResetTokenRepository recuperaciones;
    private final ServicioCorreo correo;
    private final Clock reloj;

    public ServicioVerificacionCorreo(VerificacionCorreoRepository verificaciones, AppUserRepository usuarios,
                                      PasswordResetTokenRepository recuperaciones, ServicioCorreo correo, Clock reloj) {
        this.verificaciones = verificaciones;
        this.usuarios = usuarios;
        this.recuperaciones = recuperaciones;
        this.correo = correo;
        this.reloj = reloj;
    }

    /** Genera un enlace nuevo (anulando los anteriores) y se lo manda a la persona. */
    public void enviarEnlace(AppUser usuario) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        verificaciones.findByUsuarioAndUsadoEnIsNull(usuario).forEach(anterior -> anterior.setUsadoEn(ahora));

        String token = Tokens.nuevo();
        VerificacionCorreo verificacion = new VerificacionCorreo();
        verificacion.setUsuario(usuario);
        verificacion.setTokenHash(Tokens.hash(token));
        verificacion.setVenceEn(ahora.plus(VIGENCIA));
        verificaciones.save(verificacion);

        String enlace = correo.enlace("/confirmar-correo?token=" + token);
        correo.enviar(usuario.getEmail(), "Confirma tu correo · Evalúa Concursos", """
                Hola, %s:

                Para activar tu cuenta en Evalúa Concursos abre este enlace:
                %s

                El enlace vence en 48 horas y solo sirve una vez.
                Si no fuiste tú quien se registró, ignora este mensaje.
                """.formatted(usuario.getFullName(), enlace));
    }

    /** Marca el correo como confirmado. Devuelve la cuenta para que el frontend sepa a qué concurso llevarla. */
    public AppUser confirmar(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("El enlace no es válido o ya fue usado");
        }
        VerificacionCorreo verificacion = verificaciones.findByTokenHash(Tokens.hash(token))
                .orElseThrow(() -> new IllegalArgumentException("El enlace no es válido o ya fue usado"));
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (!verificacion.vigente(ahora)) {
            throw new IllegalArgumentException("El enlace ya venció o ya fue usado. Pide uno nuevo desde el inicio de sesión.");
        }
        verificacion.setUsadoEn(ahora);
        AppUser usuario = verificacion.getUsuario();
        usuario.setCorreoVerificado(true);
        return usuarios.save(usuario);
    }

    /** Verdadero si la persona todavía tiene un enlace sin usar y sin vencer: su cupo sigue reservado. */
    @Transactional(readOnly = true)
    public boolean tieneEnlaceVigente(AppUser usuario) {
        return verificaciones.existsByUsuarioAndUsadoEnIsNullAndVenceEnAfter(usuario, LocalDateTime.now(reloj));
    }

    /** Borra una cuenta que nunca se confirmó, junto con sus enlaces. Nunca entró, así que no tiene proyectos. */
    public void borrarCuentaSinConfirmar(AppUser usuario) {
        if (usuario.isCorreoVerificado()) {
            throw new IllegalStateException("No se borra una cuenta que ya confirmó su correo");
        }
        verificaciones.deleteByUsuario(usuario);
        recuperaciones.deleteByUser(usuario);
        usuarios.delete(usuario);
        // Hibernate guarda los INSERT antes que los DELETE: fuerzo el borrado ya, por si la misma persona
        // se vuelve a registrar con ese correo en esta misma operación
        usuarios.flush();
    }

    /** Reenvía el enlace solo si la cuenta existe y falta confirmar; por fuera siempre responde igual. */
    public void reenviar(String correoUsuario) {
        if (correoUsuario == null || correoUsuario.isBlank()) return;
        usuarios.findByEmail(correoUsuario.trim().toLowerCase())
                .filter(usuario -> usuario.isActive() && !usuario.isCorreoVerificado())
                .ifPresent(this::enviarEnlace);
    }
}
