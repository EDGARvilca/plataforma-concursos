package com.concursos.plataforma.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Reglas de texto que usan varias partes del sistema; las tengo en un solo lugar para que no se desalineen. */
public final class Textos {

    private static final Pattern CORREO = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private Textos() {
    }

    /** "Colegio  Santa Rosa", "colegio santa rosa" y "COLEGIO SANTA ROSA" quedan igual; también sin tildes. */
    public static String simplificar(String texto) {
        return Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    /** Correo en minúsculas y sin espacios; lanza error si no tiene forma de correo. */
    public static String correoValido(String correo) {
        String limpio = correo == null ? "" : correo.trim().toLowerCase(Locale.ROOT);
        if (!CORREO.matcher(limpio).matches() || limpio.length() > 160) {
            throw new IllegalArgumentException("Escribe un correo válido");
        }
        return limpio;
    }

    /** Nombre de persona sin espacios de más; entre 3 y 120 caracteres. */
    public static String nombreValido(String nombre) {
        String limpio = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (limpio.length() < 3) throw new IllegalArgumentException("Escribe el nombre completo");
        if (limpio.length() > 120) throw new IllegalArgumentException("El nombre no puede superar 120 caracteres");
        return limpio;
    }

    /** La misma regla de contraseña en todo el sistema: registro, activación, recuperación y cuentas del administrador. */
    public static void exigirClave(String clave) {
        if (clave == null || clave.length() < 8) throw new IllegalArgumentException("La contraseña requiere al menos 8 caracteres");
    }

    /** Clave nueva escrita dos veces por la propia persona. */
    public static void exigirClaveNueva(String clave, String confirmacion) {
        exigirClave(clave);
        if (!clave.equals(confirmacion)) throw new IllegalArgumentException("Las contraseñas no coinciden");
    }
}
