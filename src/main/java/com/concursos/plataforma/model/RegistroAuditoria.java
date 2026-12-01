package com.concursos.plataforma.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Una línea del historial: quién hizo qué y cuándo. Guardo el nombre y el correo como texto
 * (no como relación) para que el historial siga legible aunque la cuenta cambie o se borre.
 * Nunca se edita ni se borra desde la aplicación.
 */
@Entity
@Table(name = "registros_auditoria", indexes = @Index(name = "idx_auditoria_concurso", columnList = "concursoId"))
public class RegistroAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime momento;

    @Column(nullable = false, length = 160)
    private String usuarioCorreo;

    @Column(length = 120)
    private String usuarioNombre;

    /** Nulo si la acción no es de un concurso (por ejemplo, cambios de usuarios). */
    private Long concursoId;

    @Column(nullable = false, length = 80)
    private String accion;

    @Column(length = 1000)
    private String detalle;

    protected RegistroAuditoria() {
    }

    public RegistroAuditoria(LocalDateTime momento, String usuarioCorreo, String usuarioNombre, Long concursoId,
                             String accion, String detalle) {
        this.momento = momento;
        this.usuarioCorreo = usuarioCorreo;
        this.usuarioNombre = usuarioNombre;
        this.concursoId = concursoId;
        this.accion = accion;
        this.detalle = detalle;
    }

    public Long getId() { return id; }
    public LocalDateTime getMomento() { return momento; }
    public String getUsuarioCorreo() { return usuarioCorreo; }
    public String getUsuarioNombre() { return usuarioNombre; }
    public Long getConcursoId() { return concursoId; }
    public String getAccion() { return accion; }
    public String getDetalle() { return detalle; }
}
