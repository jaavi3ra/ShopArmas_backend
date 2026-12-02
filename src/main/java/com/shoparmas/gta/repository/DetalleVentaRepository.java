package com.shoparmas.gta.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.DetalleVenta;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Integer> {
    Optional<DetalleVenta> findByIdDetalleVentaAndVenta_Usuario_IdUsuario(Integer idDetalleVenta, Integer idUsuario);

    @EntityGraph(attributePaths = "producto")
    List<DetalleVenta> findByVenta_IdVentaAndVenta_Usuario_IdUsuarioOrderByIdDetalleVentaAsc(
            Integer idVenta, Integer idUsuario);
}
