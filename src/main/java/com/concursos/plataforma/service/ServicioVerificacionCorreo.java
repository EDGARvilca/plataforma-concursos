package com.concursos.plataforma.service;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.EnlaceSeguro;
import com.concursos.plataforma.repository.AppUserRepository;
import java.time.Duration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Confirmación de correo para las cuentas que se crean solas con un código de invitación. */
@Service
@Transactional
public class ServicioVerificacionCorreo {

    static final Duration VIGENCIA = Duration.ofHours(48);

    private final ServicioEnlaces enlaces;
    private final AppUserRepository usuarios;
    private final ServicioCorreo correo;

    public ServicioVerificacionCorreo(ServicioEnlaces enlaces, AppUserRepository usuarios, ServicioCorreo correo) {
        this.enlaces = enlaces;
        this.usuarios = usuarios;
        this.correo = correo;
    }

    /** Genera un enlace nuevo (anulando los anteriores) y se lo manda a la persona. */
    public void enviarEnlace(AppUser usuario) {
        String token = enlaces.crear(usuario, EnlaceSeguro.Tipo.CONFIRMAR_CORREO, VIGENCIA);
        correo.enviar(usuario.getEmail(), "Confirma tu correo · Evalúa Concursos", """
                Hola, %s:

                Para activar tu cuenta en Evalúa Concursos abre este enlace:
                %s

                El enlace vence en 48 horas y solo sirve una vez.
                Si no fuiste tú quien se registró, ignora este mensaje.
                """.formatted(usuario.getFullName(), correo.enlace("/confirmar-correo?token=" + token)));
    }

    /** Marca el correo como confirmado. Devuelve la cuenta para que el frontend sepa a qué concurso llevarla. */
    public AppUser confirmar(String token) {
        AppUser usuario = enlaces.usar(token, EnlaceSeguro.Tipo.CONFIRMAR_CORREO,
                "El enlace ya venció o ya fue usado. Pide uno nuevo desde el inicio de sesión.");
        usuario.setCorreoVerificado(true);
        return usuarios.save(usuario);
    }

    /** Verdadero si la persona todavía tiene un enlace sin usar y sin vencer: su cupo sigue reservado. */
    @Transactional(readOnly = true)
    public boolean tieneEnlaceVigente(AppUser usuario) {
        return enlaces.tieneVigente(usuario, EnlaceSeguro.Tipo.CONFIRMAR_CORREO);
    }

    /** Borra una cuenta que nunca se confirmó, junto con sus enlaces. Nunca entró, así que no tiene proyectos. */
    public void borrarCuentaSinConfirmar(AppUser usuario) {
        if (usuario.isCorreoVerificado()) {
            throw new IllegalStateException("No se borra una cuenta que ya confirmó su correo");
        }
        enlaces.borrarDe(usuario);
        usuarios.delete(usuario);
        // Hibernate guarda los INSERT antes que los DELETE: fuerzo el borrado ya, por si la misma persona
        // se vuelve a registrar con ese correo en esta misma operación
        usuarios.flush();
    }

    /** Reenvía el enlace solo si la cuenta existe y falta confirmar; por fuera siempre responde igual. */
    public void reenviar(String correoUsuario) {
        if (correoUsuario == null || correoUsuario.isBlank()) return;
        usuarios.findByEmail(correoUsuario.trim().toLowerCase())
                .filter(usuario -> usuario.isActive() && !usuario.isCorreoVerificado() && !usuario.isInvitacionPendiente())
                .ifPresent(this::enviarEnlace);
    }
}
