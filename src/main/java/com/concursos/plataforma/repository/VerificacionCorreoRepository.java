package com.concursos.plataforma.repository;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.VerificacionCorreo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VerificacionCorreoRepository extends JpaRepository<VerificacionCorreo, Long> {

    Optional<VerificacionCorreo> findByTokenHash(String tokenHash);

    List<VerificacionCorreo> findByUsuarioAndUsadoEnIsNull(AppUser usuario);

    boolean existsByUsuarioAndUsadoEnIsNullAndVenceEnAfter(AppUser usuario, java.time.LocalDateTime ahora);

    void deleteByUsuario(AppUser usuario);
}
