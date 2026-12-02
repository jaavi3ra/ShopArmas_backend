package com.shoparmas.gta.repository;

import com.shoparmas.gta.dto.VentaHistorialDTO;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.Venta;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface VentaRepository extends JpaRepository<Venta, Integer> {
    java.util.Optional<Venta> findByUsuario_IdUsuarioAndClaveCompra(Integer idUsuario, java.util.UUID claveCompra);
    @EntityGraph(attributePaths = {"estadoVenta", "metodoEnvio", "direccion.comuna"})
    Optional<Venta> findByIdVentaAndUsuario_IdUsuario(Integer idVenta, Integer idUsuario);

    @Query("""
            select new com.shoparmas.gta.dto.VentaHistorialDTO(
                v.idVenta, v.fechaVenta, v.subtotal, v.costoEnvio, v.total,
                e.nombreEstado, coalesce(sum(d.cantidad), 0L))
            from Venta v
            join v.estadoVenta e
            left join DetalleVenta d on d.venta = v
            where v.usuario.idUsuario = :idUsuario
            group by v.idVenta, v.fechaVenta, v.subtotal, v.costoEnvio, v.total, e.nombreEstado
            order by v.fechaVenta desc, v.idVenta desc
            """)
    List<VentaHistorialDTO> listarHistorialPorUsuario(@Param("idUsuario") Integer idUsuario);
}
