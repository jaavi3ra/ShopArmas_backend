package com.shoparmas.gta.repository;

import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.EstadoVenta;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface EstadoVentaRepository extends JpaRepository<EstadoVenta, Integer> {
    java.util.Optional<EstadoVenta> findByNombreEstado(String nombreEstado);
    
}
