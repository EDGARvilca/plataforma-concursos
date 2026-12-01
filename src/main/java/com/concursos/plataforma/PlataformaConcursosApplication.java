package com.concursos.plataforma;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PlataformaConcursosApplication {

    public static void main(String[] args) {
        // Los servidores en la nube suelen estar en hora UTC (5 horas adelante de Perú).
        // Fijo la hora peruana para que "sirve hasta el 15" signifique hasta las 23:59 del 15 en Lima.
        TimeZone.setDefault(TimeZone.getTimeZone(System.getenv().getOrDefault("APP_ZONA_HORARIA", "America/Lima")));
        SpringApplication.run(PlataformaConcursosApplication.class, args);
    }
}
