package com.concursos.plataforma.service;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.EnlaceSeguro;
import com.concursos.plataforma.repository.AppUserRepository;
import java.time.Duration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** «Olvidé mi contraseña»: manda un enlace de 30 minutos y permite crear una contraseña nueva con él. */
@Service
@Transactional
public class ServicioRecuperacionClave {

    static final Duration VIGENCIA = Duration.ofMinutes(30);

    private final ServicioEnlaces enlaces;
    private final AppUserRepository usuarios;
    private final PasswordEncoder codificador;
    private final ServicioCorreo correo;

    public ServicioRecuperacionClave(ServicioEnlaces enlaces, AppUserRepository usuarios, PasswordEncoder codificador,
                                     ServicioCorreo correo) {
        this.enlaces = enlaces;
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.correo = correo;
    }

    /** Si el correo tiene cuenta, le manda el enlace. Por fuera responde igual exista o no, para no revelar quién está registrado. */
    public void solicitar(String correoUsuario) {
        if (correoUsuario == null || correoUsuario.isBlank()) return;
        usuarios.findByEmail(correoUsuario.trim().toLowerCase()).ifPresent(usuario -> {
            String token = enlaces.crear(usuario, EnlaceSeguro.Tipo.RESTABLECER_CLAVE, VIGENCIA);
            correo.enviar(usuario.getEmail(), "Recupera tu contraseña · Evalúa Concursos", """
                    Hola:

                    Pediste crear una contraseña nueva. Abre este enlace (vence en 30 minutos):
                    %s

                    Si no fuiste tú, ignora este mensaje; tu contraseña sigue igual.
                    """.formatted(correo.enlace("/restablecer-clave?token=" + token)));
        });
    }

    @Transactional(readOnly = true)
    public void validar(String token) {
        enlaces.vigente(token, EnlaceSeguro.Tipo.RESTABLECER_CLAVE, "El enlace ha expirado. Solicita uno nuevo.");
    }

    public void restablecer(String token, String clave, String confirmacion) {
        Textos.exigirClaveNueva(clave, confirmacion);
        AppUser usuario = enlaces.usar(token, EnlaceSeguro.Tipo.RESTABLECER_CLAVE, "El enlace ha expirado. Solicita uno nuevo.");
        usuario.setPassword(codificador.encode(clave));
        // El enlace le llegó a su correo, así que el correo es suyo: si era una invitación pendiente, queda activa
        usuario.setInvitacionPendiente(false);
        usuario.setCorreoVerificado(true);
        usuarios.save(usuario);
    }
}
