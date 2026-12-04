package com.concursos.plataforma.repository;

import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.InvitacionConcurso;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface InvitacionConcursoRepository extends JpaRepository<InvitacionConcurso, Long> {

    Optional<InvitacionConcurso> findByCodigo(String codigo);

    /** Igual que findByCodigo, pero bloquea la fila: así dos personas no pasan el tope de usos al mismo tiempo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InvitacionConcurso i where i.codigo = :codigo")
    Optional<InvitacionConcurso> buscarParaUsar(String codigo);

    Optional<InvitacionConcurso> findFirstByConcursoAndActivaTrueOrderByIdDesc(Competition concurso);

    List<InvitacionConcurso> findByConcursoAndActivaTrue(Competition concurso);

    boolean existsByCodigo(String codigo);

    List<InvitacionConcurso> findByConcurso(Competition concurso);
}
