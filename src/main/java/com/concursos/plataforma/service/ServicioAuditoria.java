package com.concursos.plataforma.service;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.RegistroAuditoria;
import com.concursos.plataforma.repository.RegistroAuditoriaRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historial de acciones importantes (fases, rúbrica, jurados, notas, invitaciones, usuarios).
 * Sirve para responder un reclamo: quién cambió qué y cuándo. Nunca guardo contraseñas ni tokens.
 */
@Service
@Transactional
public class ServicioAuditoria {

    private final RegistroAuditoriaRepository registros;
    private final Clock reloj;

    public ServicioAuditoria(RegistroAuditoriaRepository registros, Clock reloj) {
        this.registros = registros;
        this.reloj = reloj;
    }

    public void registrar(AppUser quien, Long concursoId, String accion, String detalle) {
        String texto = detalle == null ? null : (detalle.length() > 1000 ? detalle.substring(0, 997) + "..." : detalle);
        registros.save(new RegistroAuditoria(LocalDateTime.now(reloj), quien.getEmail(), quien.getFullName(),
                concursoId, accion, texto));
    }

    @Transactional(readOnly = true)
    public List<RegistroAuditoria> deConcurso(Long concursoId) {
        return registros.findTop200ByConcursoIdOrderByIdDesc(concursoId);
    }

    @Transactional(readOnly = true)
    public List<RegistroAuditoria> recientes() {
        return registros.findTop200ByOrderByIdDesc();
    }
}
