package com.concursos.plataforma.repository;

import com.concursos.plataforma.model.AppUser;
import com.concursos.plataforma.model.EnlaceSeguro;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnlaceSeguroRepository extends JpaRepository<EnlaceSeguro, Long> {

    Optional<EnlaceSeguro> findByTokenHashAndTipo(String tokenHash, EnlaceSeguro.Tipo tipo);

    List<EnlaceSeguro> findByUsuarioAndTipoAndUsadoEnIsNull(AppUser usuario, EnlaceSeguro.Tipo tipo);

    boolean existsByUsuarioAndTipoAndUsadoEnIsNullAndVenceEnAfter(AppUser usuario, EnlaceSeguro.Tipo tipo, LocalDateTime ahora);

    void deleteByUsuario(AppUser usuario);
}
