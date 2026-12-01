package com.concursos.plataforma.service;

import com.concursos.plataforma.dto.StoredFile;
import com.concursos.plataforma.service.almacen.AlmacenArchivos;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Recibe los archivos que se suben y los valida antes de guardarlos:
 * tamaño, extensión permitida y que el contenido sea de verdad lo que dice ser
 * (un ".pdf" tiene que empezar como PDF; un ".docx" como documento de Office, etc.).
 * Dónde se guardan lo decide AlmacenArchivos (carpeta local o Cloudflare R2).
 */
@Service
public class FileStorageService {

    private static final long MAXIMO = 25L * 1024 * 1024;
    private static final Set<String> CARPETAS = Set.of("bases", "submissions");

    // Firmas de los primeros bytes de cada formato
    private static final byte[] PDF = {'%', 'P', 'D', 'F'};
    private static final byte[] ZIP = {'P', 'K', 3, 4};                                       // docx, xlsx, pptx y zip
    private static final byte[] OLE = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0};           // doc, xls y ppt antiguos

    /** Extensión → firma esperada y tipo con el que se descarga (no confío en el que manda el navegador). */
    record Formato(byte[] firma, String tipo) {
    }

    static final Map<String, Formato> FORMATOS = Map.of(
            "pdf", new Formato(PDF, "application/pdf"),
            "doc", new Formato(OLE, "application/msword"),
            "docx", new Formato(ZIP, "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            "ppt", new Formato(OLE, "application/vnd.ms-powerpoint"),
            "pptx", new Formato(ZIP, "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            "xls", new Formato(OLE, "application/vnd.ms-excel"),
            "xlsx", new Formato(ZIP, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            "zip", new Formato(ZIP, "application/zip"));

    private final AlmacenArchivos almacen;

    public FileStorageService(AlmacenArchivos almacen) {
        this.almacen = almacen;
    }

    public StoredFile store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Selecciona un archivo para continuar");
        if (file.getSize() > MAXIMO) throw new IllegalArgumentException("El archivo supera el límite de 25 MB");
        exigirCarpeta(folder);
        String original = sanitize(file.getOriginalFilename());
        String extension = extension(original);
        Formato formato = FORMATOS.get(extension);
        if (formato == null) throw new IllegalArgumentException("Formato no permitido. Usa PDF, Office o ZIP");

        String stored = UUID.randomUUID() + "." + extension;
        try (InputStream entrada = new BufferedInputStream(file.getInputStream())) {
            exigirFirma(entrada, formato, extension);
            almacen.guardar(folder, stored, entrada, file.getSize(), formato.tipo());
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo guardar el archivo", exception);
        }
        return new StoredFile(original, stored, formato.tipo(), file.getSize());
    }

    public Resource load(String folder, String storedName) {
        if (storedName == null || storedName.isBlank()) throw new IllegalArgumentException("Archivo no disponible");
        exigirCarpeta(folder);
        return almacen.leer(folder, storedName);
    }

    /** Borra un archivo guardado. Si ya no estaba o no se puede borrar, sigo: no es motivo para fallar. */
    public void deleteQuietly(String folder, String storedName) {
        if (storedName == null || storedName.isBlank() || !CARPETAS.contains(folder)) return;
        almacen.borrar(folder, storedName);
    }

    /** Lee los primeros bytes sin consumirlos (mark/reset) y los compara con la firma del formato. */
    static void exigirFirma(InputStream entrada, Formato formato, String extension) throws IOException {
        byte[] inicio = new byte[formato.firma().length];
        entrada.mark(inicio.length);
        int leidos = entrada.readNBytes(inicio, 0, inicio.length);
        entrada.reset();
        if (leidos < inicio.length || !Arrays.equals(inicio, formato.firma())) {
            throw new IllegalArgumentException("El archivo no es un ." + extension + " válido. Revisa que no esté dañado o renombrado.");
        }
    }

    private void exigirCarpeta(String folder) {
        if (!CARPETAS.contains(folder)) throw new IllegalArgumentException("Carpeta no válida");
    }

    private String sanitize(String filename) {
        String value = filename == null ? "archivo" : Path.of(filename).getFileName().toString();
        value = Normalizer.normalize(value, Normalizer.Form.NFKC).replaceAll("[\\r\\n]", "").trim();
        return value.isBlank() ? "archivo" : value.substring(0, Math.min(value.length(), 180));
    }

    private String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
