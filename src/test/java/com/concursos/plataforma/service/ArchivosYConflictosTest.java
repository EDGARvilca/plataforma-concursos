package com.concursos.plataforma.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Institution;
import com.concursos.plataforma.model.Role;
import com.concursos.plataforma.model.Submission;
import com.concursos.plataforma.service.almacen.AlmacenArchivos;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

/** Validación real del contenido de los archivos y detección de conflictos de interés. */
class ArchivosYConflictosTest {

    /** Almacén en memoria para no tocar el disco en la prueba. */
    static class AlmacenEnMemoria implements AlmacenArchivos {
        final Map<String, byte[]> archivos = new HashMap<>();

        @Override public void guardar(String carpeta, String nombre, InputStream datos, long tamano, String tipo) throws java.io.IOException {
            archivos.put(carpeta + "/" + nombre, datos.readAllBytes());
        }
        @Override public Resource leer(String carpeta, String nombre) { return new ByteArrayResource(archivos.get(carpeta + "/" + nombre)); }
        @Override public void borrar(String carpeta, String nombre) { archivos.remove(carpeta + "/" + nombre); }
    }

    private final AlmacenEnMemoria almacen = new AlmacenEnMemoria();
    private final FileStorageService servicio = new FileStorageService(almacen);

    @Test
    void aceptaUnPdfDeVerdadYGuardaElArchivoCompleto() {
        byte[] pdf = "%PDF-1.4 contenido".getBytes();
        var guardado = servicio.store(new MockMultipartFile("archivo", "proyecto.pdf", "text/html", pdf), "submissions");

        assertThat(guardado.contentType()).isEqualTo("application/pdf"); // no confía en lo que dijo el navegador
        assertThat(almacen.archivos.values().iterator().next()).isEqualTo(pdf);
    }

    @Test
    void rechazaUnArchivoRenombradoAPdf() {
        var falso = new MockMultipartFile("archivo", "proyecto.pdf", "application/pdf", "<script>alert(1)</script>".getBytes());

        assertThatThrownBy(() -> servicio.store(falso, "submissions")).hasMessageContaining("no es un .pdf válido");
        assertThat(almacen.archivos).isEmpty();
    }

    @Test
    void aceptaDocumentosDeOfficeYRechazaExtensionesNoPermitidas() {
        byte[] docx = {'P', 'K', 3, 4, 1, 2};
        assertThat(servicio.store(new MockMultipartFile("a", "informe.docx", null, docx), "submissions").storedName()).endsWith(".docx");
        assertThatThrownBy(() -> servicio.store(new MockMultipartFile("a", "virus.exe", null, docx), "submissions"))
                .hasMessageContaining("Formato no permitido");
    }

    private Institution institucion(long id, String nombre) throws Exception {
        Institution institucion = new Institution();
        institucion.setName(nombre);
        Field campo = Institution.class.getDeclaredField("id");
        campo.setAccessible(true);
        campo.set(institucion, id);
        return institucion;
    }

    @Test
    void detectaJuradoDeLaMismaInstitucionQueElParticipanteOQueElProyecto() throws Exception {
        Institution santaRosa = institucion(2, "Colegio Santa Rosa");
        AppUser jurado = new AppUser("Jurado", "j@x.pe", "h", Role.JUDGE);
        jurado.setInstitution(santaRosa);

        AppUser alumno = new AppUser("Alumno", "a@x.pe", "h", Role.PARTICIPANT);
        alumno.setInstitution(santaRosa);
        Submission conAlumno = new Submission();
        conAlumno.setParticipant(alumno);
        assertThat(CompetitionService.conflictOfInterest(jurado, conAlumno)).contains("misma institución");

        Submission escrito = new Submission();
        escrito.setInstitutionGrade("colegio santa rosa – 5.º de secundaria");
        assertThat(CompetitionService.conflictOfInterest(jurado, escrito)).contains("misma institución");

        Submission otro = new Submission();
        otro.setInstitutionGrade("Instituto del Norte");
        assertThat(CompetitionService.conflictOfInterest(jurado, otro)).isNull();
    }
}
