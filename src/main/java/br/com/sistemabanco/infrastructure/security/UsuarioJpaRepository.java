package br.com.sistemabanco.infrastructure.security;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface UsuarioJpaRepository extends JpaRepository<UsuarioEntity, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UsuarioEntity> findByLoginAndPapel(String login, Papel papel);
}
