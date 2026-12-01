package com.concursos.plataforma.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Un enlace que se manda por correo y sirve una sola vez: confirmar el correo, activar una cuenta
 * invitada o recuperar la contraseña. En la base solo guardo el hash del token: si alguien leyera
 * la tabla, igual no podría usar los enlaces.
 */
@Entity
@Table(name = "enlaces_seguros")
public class EnlaceSeguro {

    /** Para qué sirve el enlace (un enlace de un tipo no sirve para otro). */
    public enum Tipo { CONFIRMAR_CORREO, ACTIVAR_CUENTA, RESTABLECER_CLAVE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private AppUser usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Tipo tipo;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private LocalDateTime venceEn;

    private LocalDateTime usadoEn;

    protected EnlaceSeguro() {
    }

    public EnlaceSeguro(AppUser usuario, Tipo tipo, String tokenHash, LocalDateTime venceEn) {
        this.usuario = usuario;
        this.tipo = tipo;
        this.tokenHash = tokenHash;
        this.venceEn = venceEn;
    }

    public boolean vigente(LocalDateTime ahora) {
        return usadoEn == null && venceEn.isAfter(ahora);
    }

    public void usar(LocalDateTime ahora) {
        usadoEn = ahora;
    }

    public Long getId() { return id; }
    public AppUser getUsuario() { return usuario; }
    public Tipo getTipo() { return tipo; }
    public LocalDateTime getVenceEn() { return venceEn; }
    public LocalDateTime getUsadoEn() { return usadoEn; }
}
