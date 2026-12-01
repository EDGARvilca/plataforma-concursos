package com.concursos.plataforma;

import static org.assertj.core.api.Assertions.assertThat;

import com.concursos.plataforma.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Aplica las migraciones de Flyway (las de producción) sobre una base en modo PostgreSQL y le pide a
 * Hibernate que valide que las tablas coinciden con las entidades. Si alguien cambia una entidad y
 * se olvida de crear la migración, esta prueba falla antes de que el error llegue a producción.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:migraciones;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
        // Los datos de ejemplo usan sintaxis de PostgreSQL (RETURNING) que H2 no entiende; aquí solo valido tablas
        "app.datos-ejemplo=false"})
class MigracionesTest {

    @Autowired
    private AppUserRepository usuarios;

    @Test
    void lasMigracionesCreanLasTablasQueEsperanLasEntidades() {
        // Si llegó aquí, Flyway creó las tablas y Hibernate las validó; la consulta confirma que la tabla existe
        assertThat(usuarios.count()).isZero();
    }
}
