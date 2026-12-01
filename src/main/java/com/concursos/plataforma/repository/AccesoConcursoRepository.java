package com.concursos.plataforma.repository;

import com.concursos.plataforma.model.AccesoConcurso;
import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.Competition;
import com.concursos.plataforma.model.InvitacionConcurso;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AccesoConcursoRepository extends JpaRepository<AccesoConcurso, Long> {

    Optional<AccesoConcurso> findByUsuarioAndConcurso(AppUser usuario, Competition concurso);

    /** Cupos ocupados de un código: los accesos que no fueron retirados. */
    long countByInvitacionAndRetiradoFalse(InvitacionConcurso invitacion);

    List<AccesoConcurso> findByInvitacion(InvitacionConcurso invitacion);

    List<AccesoConcurso> findByConcursoOrderByIdDesc(Competition concurso);

    /** Ids de los concursos que la persona puede ver (los que no le retiraron). */
    @Query("select a.concurso.id from AccesoConcurso a where a.usuario = :usuario and a.retirado = false")
    List<Long> concursosVisibles(AppUser usuario);

    boolean existsByUsuarioAndRetiradoTrue(AppUser usuario);

    List<AccesoConcurso> findByUsuarioAndRetiradoFalse(AppUser usuario);

    void deleteByUsuario(AppUser usuario);
}
