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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/**
 * Que un participante entró a un concurso (con el código o invitado por el organizador). Una persona puede tener varios
 * (uno por concurso), y el organizador puede retirarla de su concurso sin tocar los demás.
 * Cada acceso no retirado ocupa un cupo del código con el que se hizo.
 */
@Entity
@Table(name = "accesos_concurso", uniqueConstraints = @UniqueConstraint(columnNames = {"usuario_id", "concurso_id"}))
public class AccesoConcurso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private AppUser usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "concurso_id")
    private Competition concurso;

    /** Código con el que entró. Nulo si el organizador lo invitó directamente (por correo o Excel): no ocupa cupo del código. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invitacion_id")
    private InvitacionConcurso invitacion;

    @Column(nullable = false)
    private LocalDateTime unidoEn;

    @Column(nullable = false)
    private boolean retirado;

    private LocalDateTime retiradoEn;

    /** Solo si el concurso pide autorización del padre, madre o apoderado (participantes menores de edad). */
    @Column(length = 120)
    private String apoderado;

    private LocalDateTime autorizacionApoderadoEn;

    public Long getId() { return id; }
    public AppUser getUsuario() { return usuario; }
    public void setUsuario(AppUser usuario) { this.usuario = usuario; }
    public Competition getConcurso() { return concurso; }
    public void setConcurso(Competition concurso) { this.concurso = concurso; }
    public InvitacionConcurso getInvitacion() { return invitacion; }
    public void setInvitacion(InvitacionConcurso invitacion) { this.invitacion = invitacion; }
    public LocalDateTime getUnidoEn() { return unidoEn; }
    public void setUnidoEn(LocalDateTime unidoEn) { this.unidoEn = unidoEn; }
    public boolean isRetirado() { return retirado; }
    public LocalDateTime getRetiradoEn() { return retiradoEn; }
    public String getApoderado() { return apoderado; }
    public LocalDateTime getAutorizacionApoderadoEn() { return autorizacionApoderadoEn; }

    public void retirar(LocalDateTime cuando) {
        retirado = true;
        retiradoEn = cuando;
    }

    public void registrarApoderado(String nombre, LocalDateTime cuando) {
        apoderado = nombre;
        autorizacionApoderadoEn = cuando;
    }
}
