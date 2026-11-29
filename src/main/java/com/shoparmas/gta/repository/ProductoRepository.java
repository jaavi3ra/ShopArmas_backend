package com.shoparmas.gta.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface ProductoRepository extends JpaRepository<Producto, Integer> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Producto p where p.idProducto = :id")
    Optional<Producto> bloquearParaCompra(Integer id);
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = """
            update producto set activo = activo
            where id_producto = :id and cast(xmin as text) = :revision
            """, nativeQuery = true)
    int reservarRevision(Integer id, String revision);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = """
            update producto set activo = :activo
            where id_producto = :id and cast(xmin as text) = :revision
            """, nativeQuery = true)
    int cambiarPublicacion(Integer id, boolean activo, String revision);

    @org.springframework.data.jpa.repository.Query(value = """
            select cast(xmin as text) from producto where id_producto = :id
            """, nativeQuery = true)
    String consultarRevision(Integer id);

    List<Producto> findAllByActivoTrue();

    Optional<Producto> findByIdProductoAndActivoTrue(Integer idProducto);
    
}
