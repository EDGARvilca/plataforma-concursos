package com.concursos.plataforma.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Código que el organizador comparte para que los participantes se registren solos en un concurso.
 * Un mismo código sirve para todos; el rol lo pone el sistema (siempre Participante), no la persona.
 */
@Entity
@Table(name = "invitaciones_concurso")
public class InvitacionConcurso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "competition_id")
    private Competition concurso;

    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    /** Último día en que el código sirve. Si es nulo, no vence por fecha. */
    private LocalDate venceEn;

    /** Cuántas personas como máximo pueden registrarse. Si es nulo, no hay tope. */
    private Integer maximoUsos;

    @Column(nullable = false)
    private int usos;

    /** Por ejemplo "une.edu.pe": solo se aceptan correos de ese dominio. Nulo = cualquier correo. */
    @Column(length = 120)
    private String dominioPermitido;

    @Column(nullable = false)
    private boolean activa = true;

    /** Si es verdadero, al inscribirse se pide el nombre y la autorización del padre, madre o apoderado. */
    private Boolean requiereApoderado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creada_por_id")
    private AppUser creadaPor;

    @Column(nullable = false)
    private LocalDateTime creadaEn;

    /**
     * Devuelve por qué el código ya no sirve, o vacío si todavía se puede usar.
     * Lo separo así para que el organizador vea el motivo y el participante reciba un mensaje claro.
     */
    public Optional<String> motivoNoDisponible(LocalDate hoy) {
        if (!activa) return Optional.of("El código fue desactivado por el organizador");
        if (venceEn != null && hoy.isAfter(venceEn)) return Optional.of("El código ya venció");
        // Aunque el código siga vigente, sin inscripciones abiertas no tiene sentido crear cuentas
        if (concurso.getEndDate() != null && hoy.isAfter(concurso.getEndDate())) {
            return Optional.of("Las inscripciones del concurso ya cerraron");
        }
        if (maximoUsos != null && usos >= maximoUsos) return Optional.of("El código llegó al máximo de inscritos");
        if (concurso.getStatus() == CompetitionStatus.DRAFT) return Optional.of("El concurso todavía no abre inscripciones");
        if (concurso.getStatus() != CompetitionStatus.OPEN) return Optional.of("El concurso ya no recibe inscripciones");
        return Optional.empty();
    }

    /** Verdadero si el correo pertenece al dominio permitido (o si no hay restricción). */
    public boolean aceptaCorreo(String correo) {
        return dominioPermitido == null || correo.toLowerCase().endsWith("@" + dominioPermitido);
    }

    /** Los usos se recalculan contando los accesos vigentes; así el número nunca se descuadra. */
    public void setUsos(int usos) {
        this.usos = usos;
    }

    public Long getId() { return id; }
    public Competition getConcurso() { return concurso; }
    public void setConcurso(Competition concurso) { this.concurso = concurso; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public LocalDate getVenceEn() { return venceEn; }
    public void setVenceEn(LocalDate venceEn) { this.venceEn = venceEn; }
    public Integer getMaximoUsos() { return maximoUsos; }
    public void setMaximoUsos(Integer maximoUsos) { this.maximoUsos = maximoUsos; }
    public int getUsos() { return usos; }
    public String getDominioPermitido() { return dominioPermitido; }
    public void setDominioPermitido(String dominioPermitido) { this.dominioPermitido = dominioPermitido; }
    public boolean isActiva() { return activa; }
    public boolean isRequiereApoderado() { return requiereApoderado != null && requiereApoderado; }
    public void setRequiereApoderado(boolean requiereApoderado) { this.requiereApoderado = requiereApoderado; }
    public void setActiva(boolean activa) { this.activa = activa; }
    public AppUser getCreadaPor() { return creadaPor; }
    public void setCreadaPor(AppUser creadaPor) { this.creadaPor = creadaPor; }
    public LocalDateTime getCreadaEn() { return creadaEn; }
    public void setCreadaEn(LocalDateTime creadaEn) { this.creadaEn = creadaEn; }
}
