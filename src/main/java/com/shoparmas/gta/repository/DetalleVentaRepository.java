package com.shoparmas.gta.repository;

import java.util.Optional;
import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.DetalleVenta;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Integer> {
    Optional<DetalleVenta> findByIdDetalleVentaAndVenta_Usuario_IdUsuario(Integer idDetalleVenta, Integer idUsuario);
}
