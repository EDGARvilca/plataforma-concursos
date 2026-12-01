package com.concursos.plataforma.service.almacen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;

/** Guarda los archivos en una carpeta del servidor (por defecto ./data/uploads). Ideal para desarrollo. */
@Component
@ConditionalOnProperty(name = "app.storage.tipo", havingValue = "local", matchIfMissing = true)
public class AlmacenLocal implements AlmacenArchivos {

    private final Path raiz;

    public AlmacenLocal(@Value("${app.storage.location:./data/uploads}") String ubicacion) throws IOException {
        raiz = Path.of(ubicacion).toAbsolutePath().normalize();
        Files.createDirectories(raiz.resolve("bases"));
        Files.createDirectories(raiz.resolve("submissions"));
    }

    @Override
    public void guardar(String carpeta, String nombre, InputStream datos, long tamano, String tipoContenido) throws IOException {
        Files.copy(datos, ruta(carpeta, nombre), StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public Resource leer(String carpeta, String nombre) {
        try {
            Resource recurso = new UrlResource(ruta(carpeta, nombre).toUri());
            if (!recurso.exists() || !recurso.isReadable()) throw new IllegalArgumentException("El archivo ya no está disponible");
            return recurso;
        } catch (IOException fallo) {
            throw new IllegalStateException("No se pudo leer el archivo", fallo);
        }
    }

    @Override
    public void borrar(String carpeta, String nombre) {
        try {
            Files.deleteIfExists(ruta(carpeta, nombre));
        } catch (IOException ignorado) {
            // queda un archivo huérfano en disco, pero el registro ya no existe
        }
    }

    /** Evita que un nombre como "../../algo" salga de la carpeta de archivos. */
    private Path ruta(String carpeta, String nombre) {
        Path directorio = raiz.resolve(carpeta).normalize();
        Path archivo = directorio.resolve(nombre).normalize();
        if (!archivo.startsWith(directorio)) throw new IllegalArgumentException("Ruta de archivo no válida");
        return archivo;
    }
}
