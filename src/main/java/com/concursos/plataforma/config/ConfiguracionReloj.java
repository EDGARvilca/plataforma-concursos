package com.concursos.plataforma.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Un solo reloj para toda la app; en las pruebas lo reemplazo por uno fijo para controlar las fechas. */
@Configuration
public class ConfiguracionReloj {

    @Bean
    Clock reloj() {
        return Clock.systemDefaultZone();
    }
}
