package com.concursos.plataforma.service;

import com.concursos.plataforma.model.AccesoConcurso;
import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.EnlaceSeguro;
import com.concursos.plataforma.model.Institution;
import com.concursos.plataforma.model.Role;
import com.concursos.plataforma.repository.AccesoConcursoRepository;
import com.concursos.plataforma.repository.AppUserRepository;
import com.concursos.plataforma.repository.InstitutionRepository;
import com.concursos.plataforma.repository.InvitacionConcursoRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Cuentas que crea otra persona (el administrador o un organizador) y que la invitada activa sola:
 * se crean sin contraseña conocida, le llega un enlace y ella misma la crea. Así nadie más conoce su clave.
 *
 * Aquí también vive la lectura de listas (Excel o CSV) y la plantilla, que comparten
 * la invitación de jurados/organizadores (administrador) y la de participantes (organizador del concurso).
 */
@Service
@Transactional
public class ServicioCuentasInvitadas {

    /** Una fila con problema de la lista importada. */
    public record FilaConError(int fila, String correo, String motivo) {
    }

    public record ResultadoImportacion(int invitados, List<FilaConError> errores) {
    }

    /** Lo que ve la persona al abrir el enlace, antes de crear su contraseña. */
    public record DatosActivacion(String nombre, String correo, String rol, boolean requiereApoderado) {
    }

    /** Lo que llena la persona en la página de activación. */
    public record SolicitudActivar(String token, String clave, String confirmacion, boolean aceptaPrivacidad,
                                   String apoderado, boolean autorizaApoderado) {
    }

    /** Qué hacer con cada fila de la lista; si la fila tiene un problema, lanza IllegalArgumentException con el motivo. */
    @FunctionalInterface
    public interface ProcesarFila {
        void procesar(String[] celdas);
    }

    static final Duration VIGENCIA = Duration.ofDays(7);
    static final int MAXIMO_FILAS = 500;
    static final String[] COLUMNAS_USUARIOS = {"Nombre completo", "Correo", "Rol", "Institución (opcional)"};
    static final String[] COLUMNAS_PARTICIPANTES = {"Nombre completo", "Correo"};
    private static final Map<String, Role> ROLES = Map.of(
            "jurado", Role.JUDGE, "judge", Role.JUDGE,
            "organizador", Role.ORGANIZER, "organizer", Role.ORGANIZER,
            "administrador", Role.ADMIN, "admin", Role.ADMIN);
    private static final String PARTICIPANTES_DESDE_EL_CONCURSO =
            "Los participantes se invitan desde su concurso (Configuración del concurso → Invitación de participantes), así quedan inscritos en él";

    private final AppUserRepository usuarios;
    private final InstitutionRepository instituciones;
    private final AccesoConcursoRepository accesos;
    private final InvitacionConcursoRepository codigos;
    private final ServicioEnlaces enlaces;
    private final PasswordEncoder codificador;
    private final ServicioCorreo correo;
    private final Clock reloj;

    public ServicioCuentasInvitadas(AppUserRepository usuarios, InstitutionRepository instituciones,
                                    AccesoConcursoRepository accesos, InvitacionConcursoRepository codigos,
                                    ServicioEnlaces enlaces, PasswordEncoder codificador, ServicioCorreo correo, Clock reloj) {
        this.usuarios = usuarios;
        this.instituciones = instituciones;
        this.accesos = accesos;
        this.codigos = codigos;
        this.enlaces = enlaces;
        this.codificador = codificador;
        this.correo = correo;
        this.reloj = reloj;
    }

    // ---------------- Jurados, organizadores y administradores (los invita el administrador) ----------------

    public AppUser invitarPersonal(String nombre, String correoUsuario, Role rol, Long institucionId, AppUser quienInvita) {
        Institution institucion = institucionId == null ? null : instituciones.findById(institucionId)
                .orElseThrow(() -> new IllegalArgumentException("Institución no válida"));
        return invitarPersonal(nombre, correoUsuario, rol, institucion, quienInvita);
    }

    private AppUser invitarPersonal(String nombre, String correoUsuario, Role rol, Institution institucion, AppUser quienInvita) {
        if (rol == null) throw new IllegalArgumentException("Elige el rol");
        if (rol == Role.PARTICIPANT) throw new IllegalArgumentException(PARTICIPANTES_DESDE_EL_CONCURSO);
        AppUser usuario = crearPendiente(nombre, correoUsuario, rol, institucion, false);
        enviarInvitacion(usuario, quienInvita, null);
        return usuario;
    }

    /** Columnas: Nombre completo · Correo · Rol · Institución (opcional). */
    public ResultadoImportacion importarPersonal(MultipartFile archivo, AppUser quienInvita) {
        Map<String, Institution> porNombre = new HashMap<>();
        instituciones.findAll().forEach(i -> porNombre.put(Textos.simplificar(i.getName()), i));
        return procesarLista(archivo, celdas -> {
            Role rol = rolDe(celda(celdas, 2));
            Institution institucion = null;
            String textoInstitucion = celda(celdas, 3);
            if (!textoInstitucion.isEmpty()) {
                institucion = porNombre.get(Textos.simplificar(textoInstitucion));
                if (institucion == null) throw new IllegalArgumentException("La institución «" + textoInstitucion + "» no está registrada");
            }
            invitarPersonal(celda(celdas, 0), celda(celdas, 1), rol, institucion, quienInvita);
        });
    }

    // ---------------- Piezas que también usa la invitación de participantes ----------------

    /** Crea la cuenta sin contraseña conocida: hasta que active su cuenta, nadie puede entrar con ella. */
    public AppUser crearPendiente(String nombre, String correoUsuario, Role rol, Institution institucion, boolean soloSusConcursos) {
        String nombreLimpio = Textos.nombreValido(nombre);
        String correoLimpio = Textos.correoValido(correoUsuario);
        if (usuarios.findByEmail(correoLimpio).isPresent()) throw new IllegalArgumentException("Ya existe una cuenta con ese correo");
        AppUser usuario = new AppUser(nombreLimpio, correoLimpio, codificador.encode(Tokens.nuevo()), rol);
        usuario.setInstitution(institucion);
        usuario.setActive(true);
        usuario.setCorreoVerificado(false);
        usuario.setInvitacionPendiente(true);
        usuario.setSoloSusConcursos(soloSusConcursos);
        usuario.setCreadoEn(LocalDateTime.now(reloj));
        return usuarios.save(usuario);
    }

    /** Manda (o vuelve a mandar) el enlace para crear la contraseña. El anterior deja de servir. */
    public void enviarInvitacion(AppUser usuario, AppUser quienInvita, String concurso) {
        if (!usuario.isInvitacionPendiente()) throw new IllegalArgumentException("Esa persona ya activó su cuenta");
        String token = enlaces.crear(usuario, EnlaceSeguro.Tipo.ACTIVAR_CUENTA, VIGENCIA);
        String motivo = concurso == null
                ? "te invitó a Evalúa Concursos como " + usuario.getRole().getLabel().toLowerCase(Locale.ROOT)
                : "te inscribió como participante en «" + concurso + "»";
        correo.enviar(usuario.getEmail(), "Te invitaron a Evalúa Concursos", """
                Hola, %s:

                %s %s.
                Para entrar, crea tu contraseña en este enlace:
                %s

                El enlace vence en 7 días y solo sirve una vez.
                Si no esperabas esta invitación, puedes ignorar este mensaje.
                """.formatted(usuario.getFullName(), quienInvita.getFullName(), motivo,
                correo.enlace("/activar-cuenta?token=" + token)));
    }

    /** Aviso para quien ya tenía cuenta y fue inscrito en un concurso nuevo: no necesita activar nada. */
    public void avisarInscripcion(AppUser usuario, AppUser quienInvita, String concurso) {
        correo.enviar(usuario.getEmail(), "Te inscribieron en «" + concurso + "»", """
                Hola, %s:

                %s te inscribió como participante en «%s».
                Entra con tu cuenta de siempre para registrar tu proyecto:
                %s
                """.formatted(usuario.getFullName(), quienInvita.getFullName(), concurso, correo.enlace("/ingreso")));
    }

    // ---------------- Activación (la hace la persona invitada) ----------------

    @Transactional(readOnly = true)
    public DatosActivacion consultar(String token) {
        AppUser usuario = enlaces.vigente(token, EnlaceSeguro.Tipo.ACTIVAR_CUENTA, ENLACE_VENCIDO).getUsuario();
        return new DatosActivacion(usuario.getFullName(), usuario.getEmail(), usuario.getRole().getLabel(),
                !sinAutorizacionDeApoderado(usuario).isEmpty());
    }

    /** La persona crea su contraseña: la cuenta queda activa y con el correo confirmado (le llegó el enlace). */
    public AppUser activar(SolicitudActivar solicitud) {
        Textos.exigirClaveNueva(solicitud.clave(), solicitud.confirmacion());
        if (!solicitud.aceptaPrivacidad()) {
            throw new IllegalArgumentException("Para activar tu cuenta debes aceptar la política de privacidad");
        }
        AppUser usuario = enlaces.vigente(solicitud.token(), EnlaceSeguro.Tipo.ACTIVAR_CUENTA, ENLACE_VENCIDO).getUsuario();
        LocalDateTime ahora = LocalDateTime.now(reloj);

        // Si es menor de edad en un concurso que lo exige, la autorización del apoderado va antes de activar
        List<AccesoConcurso> faltaApoderado = sinAutorizacionDeApoderado(usuario);
        if (!faltaApoderado.isEmpty()) {
            String apoderado = solicitud.apoderado() == null ? "" : solicitud.apoderado().trim();
            if (apoderado.length() < 3 || apoderado.length() > 120) {
                throw new IllegalArgumentException("Escribe el nombre completo de tu padre, madre o apoderado");
            }
            if (!solicitud.autorizaApoderado()) {
                throw new IllegalArgumentException("Este concurso necesita la autorización de tu padre, madre o apoderado");
            }
            faltaApoderado.forEach(acceso -> acceso.registrarApoderado(apoderado, ahora));
        }

        enlaces.usar(solicitud.token(), EnlaceSeguro.Tipo.ACTIVAR_CUENTA, ENLACE_VENCIDO);
        usuario.setPassword(codificador.encode(solicitud.clave()));
        usuario.setCorreoVerificado(true);
        usuario.setInvitacionPendiente(false);
        usuario.setAceptoPrivacidadEn(ahora);
        return usuarios.save(usuario);
    }

    private static final String ENLACE_VENCIDO = "El enlace ya venció o ya fue usado. Pide que te reenvíen la invitación.";

    /** Concursos de la persona que piden autorización del apoderado y todavía no la tienen. */
    private List<AccesoConcurso> sinAutorizacionDeApoderado(AppUser usuario) {
        return accesos.findByUsuarioAndRetiradoFalse(usuario).stream()
                .filter(acceso -> acceso.getApoderado() == null)
                .filter(acceso -> codigos.findFirstByConcursoAndActivaTrueOrderByIdDesc(acceso.getConcurso())
                        .map(codigo -> codigo.isRequiereApoderado()).orElse(false))
                .toList();
    }

    // ---------------- Listas en Excel o CSV ----------------

    /**
     * Lee la lista y procesa cada fila por separado: las que fallan se informan con su número de fila
     * y su motivo, sin frenar al resto. La primera fila son los títulos.
     */
    public ResultadoImportacion procesarLista(MultipartFile archivo, ProcesarFila porFila) {
        List<String[]> filas = leerLista(archivo);
        int invitados = 0;
        List<FilaConError> errores = new ArrayList<>();
        for (int i = 0; i < filas.size(); i++) {
            String[] celdas = filas.get(i);
            if (String.join("", celdas).isBlank()) continue;
            try {
                porFila.procesar(celdas);
                invitados++;
            } catch (IllegalArgumentException problema) {
                // +2: una por los títulos y otra porque Excel cuenta las filas desde 1
                errores.add(new FilaConError(i + 2, celda(celdas, 1), problema.getMessage()));
            }
        }
        return new ResultadoImportacion(invitados, errores);
    }

    static List<String[]> leerLista(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) throw new IllegalArgumentException("Selecciona el archivo con la lista");
        String nombre = archivo.getOriginalFilename() == null ? "" : archivo.getOriginalFilename().toLowerCase(Locale.ROOT);
        List<String[]> filas;
        try (InputStream entrada = archivo.getInputStream()) {
            if (nombre.endsWith(".xlsx") || nombre.endsWith(".xls")) filas = leerExcel(entrada);
            else if (nombre.endsWith(".csv")) filas = leerCsv(entrada);
            else throw new IllegalArgumentException("Sube la lista en Excel (.xlsx) o CSV (.csv)");
        } catch (IOException fallo) {
            throw new IllegalArgumentException("No se pudo leer el archivo. Revisa que sea la plantilla en Excel o CSV.");
        }
        if (filas.size() > MAXIMO_FILAS) {
            throw new IllegalArgumentException("El archivo tiene " + filas.size() + " filas; el máximo es " + MAXIMO_FILAS + " por vez");
        }
        return filas;
    }

    /** Plantilla de Excel con los títulos indicados y filas de ejemplo. */
    public byte[] plantilla(String[] columnas, String[][] ejemplos) throws IOException {
        try (Workbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            Sheet hoja = libro.createSheet("Lista");
            CellStyle negrita = libro.createCellStyle();
            Font fuente = libro.createFont();
            fuente.setBold(true);
            negrita.setFont(fuente);
            Row titulos = hoja.createRow(0);
            for (int c = 0; c < columnas.length; c++) {
                Cell celda = titulos.createCell(c);
                celda.setCellValue(columnas[c]);
                celda.setCellStyle(negrita);
            }
            for (int f = 0; f < ejemplos.length; f++) {
                Row fila = hoja.createRow(f + 1);
                for (int c = 0; c < ejemplos[f].length; c++) fila.createCell(c).setCellValue(ejemplos[f][c]);
            }
            for (int c = 0; c < columnas.length; c++) hoja.setColumnWidth(c, 32 * 256);
            libro.write(salida);
            return salida.toByteArray();
        }
    }

    /** Plantilla del administrador: jurados, organizadores y administradores. */
    @Transactional(readOnly = true)
    public byte[] plantillaPersonal() throws IOException {
        String institucion = instituciones.findAllByOrderByName().stream().findFirst().map(Institution::getName).orElse("");
        return plantilla(COLUMNAS_USUARIOS, new String[][] {
                {"María López Quispe", "maria.lopez@correo.pe", "Jurado", institucion},
                {"Carlos Rojas Díaz", "carlos.rojas@correo.pe", "Organizador", ""}});
    }

    private static List<String[]> leerExcel(InputStream entrada) throws IOException {
        List<String[]> filas = new ArrayList<>();
        DataFormatter formato = new DataFormatter();
        try (Workbook libro = WorkbookFactory.create(entrada)) {
            Sheet hoja = libro.getSheetAt(0);
            for (int r = 1; r <= hoja.getLastRowNum(); r++) {
                Row fila = hoja.getRow(r);
                if (fila == null) continue;
                String[] celdas = new String[4];
                for (int c = 0; c < 4; c++) celdas[c] = formato.formatCellValue(fila.getCell(c)).trim();
                filas.add(celdas);
            }
        }
        return filas;
    }

    /** CSV separado por comas o por punto y coma (Excel en español guarda con punto y coma). */
    static List<String[]> leerCsv(InputStream entrada) throws IOException {
        String texto = new String(entrada.readAllBytes(), StandardCharsets.UTF_8).replace("﻿", "");
        List<String[]> filas = new ArrayList<>();
        String[] lineas = texto.split("\\r?\\n");
        for (int l = 1; l < lineas.length; l++) {
            String linea = lineas[l];
            String[] celdas = linea.split(linea.contains(";") ? ";" : ",", -1);
            for (int c = 0; c < celdas.length; c++) celdas[c] = celdas[c].trim().replaceAll("^\"|\"$", "");
            filas.add(celdas);
        }
        return filas;
    }

    static String celda(String[] celdas, int indice) {
        return indice < celdas.length && celdas[indice] != null ? celdas[indice].trim() : "";
    }

    static Role rolDe(String texto) {
        if (Textos.simplificar(texto).startsWith("participante")) throw new IllegalArgumentException(PARTICIPANTES_DESDE_EL_CONCURSO);
        Role rol = ROLES.get(Textos.simplificar(texto));
        if (rol == null) throw new IllegalArgumentException("Rol no reconocido: «" + texto.trim() + "». Usa Jurado, Organizador o Administrador");
        return rol;
    }
}
