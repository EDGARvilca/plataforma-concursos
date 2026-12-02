package com.concursos.plataforma;

import static org.assertj.core.api.Assertions.assertThat;

import com.concursos.plataforma.service.almacen.AlmacenArchivos;
import com.concursos.plataforma.service.almacen.AlmacenR2;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * La app tiene que arrancar con los archivos en R2, como en producción (con claves de mentira:
 * aquí no se conecta, solo se arma el cliente). Esta prueba existe porque una vez no arrancaba en Render.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:conr2;DB_CLOSE_DELAY=-1",
        "app.storage.tipo=r2",
        "app.r2.cuenta=cuenta-de-prueba",
        "app.r2.bucket=bucket-de-prueba",
        "app.r2.clave-acceso=clave",
        "app.r2.clave-secreta=secreto"})
class ArranqueConR2Test {

    @Autowired
    private AlmacenArchivos almacen;

    @Test
    void arrancaUsandoR2() {
        assertThat(almacen).isInstanceOf(AlmacenR2.class);
    }
}
