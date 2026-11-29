package com.shoparmas.gta.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from Usuario u where u.idUsuario = :id and u.activo = true")
    java.util.Optional<Usuario> bloquearComprador(Integer id);
    @EntityGraph(attributePaths = "rol")
    Optional<Usuario> findByCorreo(String correo);

    @EntityGraph(attributePaths = "rol")
    Optional<Usuario> findWithRolByIdUsuario(Integer idUsuario);
    
}
