package com.shoparmas.gta.repository;

import java.util.Optional;
import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.Venta;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface VentaRepository extends JpaRepository<Venta, Integer> {
    java.util.Optional<Venta> findByUsuario_IdUsuarioAndClaveCompra(Integer idUsuario, java.util.UUID claveCompra);
    Optional<Venta> findByIdVentaAndUsuario_IdUsuario(Integer idVenta, Integer idUsuario);
}
