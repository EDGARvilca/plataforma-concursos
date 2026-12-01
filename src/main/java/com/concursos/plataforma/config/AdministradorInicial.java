package com.concursos.plataforma.config;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Role;
import com.concursos.plataforma.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * En producción no hay cuentas demo. Si todavía no existe ningún administrador, creo uno con
 * ADMIN_NOMBRE, ADMIN_CORREO y ADMIN_CLAVE. Después de entrar conviene cambiar la clave y
 * borrar ADMIN_CLAVE de las variables de Render.
 */
@Configuration
@Profile("prod")
public class AdministradorInicial {

    private static final Logger registro = LoggerFactory.getLogger(AdministradorInicial.class);

    @Bean
    CommandLineRunner crearAdministradorInicial(AppUserRepository usuarios, PasswordEncoder codificador,
                                                @Value("${ADMIN_NOMBRE:Administrador}") String nombre,
                                                @Value("${ADMIN_CORREO:}") String correo,
                                                @Value("${ADMIN_CLAVE:}") String clave) {
        return args -> {
            if (usuarios.countByRole(Role.ADMIN) > 0) return;
            if (correo.isBlank() || clave.length() < 12) {
                registro.warn("No hay administrador. Define ADMIN_CORREO y ADMIN_CLAVE (mínimo 12 caracteres) y reinicia.");
                return;
            }
            usuarios.save(new AppUser(nombre, correo.trim().toLowerCase(), codificador.encode(clave), Role.ADMIN));
            registro.info("Administrador inicial creado: {}", correo);
        };
    }
}
