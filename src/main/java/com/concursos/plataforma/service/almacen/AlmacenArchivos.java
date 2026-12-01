package com.concursos.plataforma.service.almacen;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.Resource;

/**
 * Dónde viven los archivos subidos (bases y proyectos). Hay dos formas:
 * - AlmacenLocal: una carpeta del servidor, para desarrollo;
 * - AlmacenR2: Cloudflare R2, para producción (el disco de Render se borra en cada reinicio).
 * Se elige con app.storage.tipo. Las validaciones (tamaño, tipo, contenido) las hace FileStorageService antes.
 */
public interface AlmacenArchivos {

    void guardar(String carpeta, String nombre, InputStream datos, long tamano, String tipoContenido) throws IOException;

    /** Lanza IllegalArgumentException si el archivo ya no existe. */
    Resource leer(String carpeta, String nombre);

    /** Si no existe o no se puede borrar, no pasa nada: no es motivo para fallar la operación. */
    void borrar(String carpeta, String nombre);
}
