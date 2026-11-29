package com.shoparmas.gta.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.Direccion;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface DireccionRepository extends JpaRepository<Direccion, Integer> {
    List<Direccion> findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(Integer idUsuario);

    Optional<Direccion> findByIdDireccionAndUsuario_IdUsuario(Integer idDireccion, Integer idUsuario);
}
