package com.concursos.plataforma.model;
import jakarta.persistence.*;
@Entity @Table(name="app_users")
public class AppUser {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @Column(nullable=false) private String fullName;
  @Column(nullable=false, unique=true) private String email;
  @Column(nullable=false) private String password;
  @Enumerated(EnumType.STRING) @Column(nullable=false) private Role role;
  /** Nullable: las cuentas anteriores a este campo se consideran activas. */
  private Boolean active;
  @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="institution_id") private Institution institution;
  /** Nulo en las cuentas creadas por el administrador: esas se consideran verificadas. */
  private Boolean correoVerificado;
  /** Código con el que creó su cuenta (si se registró solo). Los concursos a los que entró están en AccesoConcurso. */
  @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="invitacion_id") private InvitacionConcurso invitacion;
  private java.time.LocalDateTime creadoEn;
  /** Cuándo aceptó la política de privacidad (solo las cuentas que se registran solas). */
  private java.time.LocalDateTime aceptoPrivacidadEn;
  /** Participante invitado directamente por un organizador: igual que quien entra con código, solo ve sus concursos. */
  private Boolean soloSusConcursos;
  /** Verdadero mientras la persona invitada todavía no crea su contraseña. */
  private Boolean invitacionPendiente;
  public AppUser(){}
  public AppUser(String fullName,String email,String password,Role role){this.fullName=fullName;this.email=email;this.password=password;this.role=role;}
  public Long getId(){return id;} public String getFullName(){return fullName;} public void setFullName(String v){fullName=v;}
  public String getEmail(){return email;} public void setEmail(String v){email=v;} public String getPassword(){return password;} public void setPassword(String v){password=v;}
  public Role getRole(){return role;} public void setRole(Role v){role=v;}
  public boolean isActive(){return active==null||active;} public void setActive(boolean v){active=v;}
  public Institution getInstitution(){return institution;} public void setInstitution(Institution v){institution=v;}
  public boolean isCorreoVerificado(){return correoVerificado==null||correoVerificado;} public void setCorreoVerificado(boolean v){correoVerificado=v;}
  public InvitacionConcurso getInvitacion(){return invitacion;} public void setInvitacion(InvitacionConcurso v){invitacion=v;}
  public java.time.LocalDateTime getCreadoEn(){return creadoEn;} public void setCreadoEn(java.time.LocalDateTime v){creadoEn=v;}
  public java.time.LocalDateTime getAceptoPrivacidadEn(){return aceptoPrivacidadEn;} public void setAceptoPrivacidadEn(java.time.LocalDateTime v){aceptoPrivacidadEn=v;}
  public boolean isInvitacionPendiente(){return invitacionPendiente!=null&&invitacionPendiente;} public void setInvitacionPendiente(boolean v){invitacionPendiente=v;}
  /**
   * Participantes que llegaron por un concurso (con su código o invitados por el organizador): solo ven los
   * concursos a los que entraron. Las cuentas creadas por el administrador ven todas las convocatorias abiertas.
   */
  public boolean isSoloSusConcursos(){return invitacion!=null||Boolean.TRUE.equals(soloSusConcursos);}
  public void setSoloSusConcursos(boolean v){soloSusConcursos=v;}
}
