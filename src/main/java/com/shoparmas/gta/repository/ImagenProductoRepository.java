package com.shoparmas.gta.repository;

import org.springframework.stereotype.Repository;
import com.shoparmas.gta.model.ImagenProducto;
import org.springframework.data.jpa.repository.JpaRepository;

@Repository
public interface ImagenProductoRepository extends JpaRepository<ImagenProducto, Integer> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select i from ImagenProducto i where i.idImagen = :id")
    java.util.Optional<ImagenProducto> bloquearPorId(@org.springframework.data.repository.query.Param("id") Integer id);

    boolean existsByUrlImagen(String urlImagen);

    java.util.List<ImagenProducto> findByProducto_IdProductoOrderByImagenPrincipalDescIdImagenAsc(Integer idProducto);

    java.util.List<ImagenProducto> findByProducto_IdProductoInOrderByImagenPrincipalDescIdImagenAsc(
            java.util.Collection<Integer> idsProducto);
    
}
