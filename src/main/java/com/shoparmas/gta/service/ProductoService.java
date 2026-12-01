package com.shoparmas.gta.service;

import com.shoparmas.gta.repository.EstadoArmaRepository;
import com.shoparmas.gta.repository.SubcategoriaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Optional;

import com.shoparmas.gta.DTO.ProductoDTO;
import com.shoparmas.gta.model.Producto;
import com.shoparmas.gta.repository.ProductoRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductoService {
    @Autowired 
    private ProductoRepository productoRepository;
    @Autowired
    private com.shoparmas.gta.repository.ImagenProductoRepository imagenProductoRepository;
    @Autowired
    private EstadoArmaRepository estadoArmaRepository;
    @Autowired
    private SubcategoriaRepository subcategoriaRepository;

    private Producto buscarProducto(Integer idProducto) {
        return productoRepository.findById(idProducto)
                .orElseThrow(() -> new RuntimeException("Producto no encontrado con ID: " + idProducto));
    }

    private ProductoDTO convertirADTO(Producto producto) {
        ProductoDTO dto = new ProductoDTO();

        dto.setIdProducto(producto.getIdProducto());
        dto.setNombreProducto(producto.getNombreProducto());
        dto.setSlug(producto.getSlug());
        dto.setDescripcion(producto.getDescripcion());
        dto.setPrecio(producto.getPrecio());
        dto.setPuntosRp(producto.getPuntosRp());
        dto.setStock(producto.getStock());
        dto.setIdEstadoArma(producto.getEstadoArma().getIdEstadoArma());
        dto.setIdSubcategoria(producto.getSubcategoria().getIdSubcategoria());
        dto.setDano(producto.getDano());
        dto.setPrecisionArma(producto.getPrecisionArma());
        dto.setAlcance(producto.getAlcance());
        dto.setEsDrop(producto.getEsDrop());
        dto.setFechaRegistro(producto.getFechaRegistro());
        dto.setActivo(producto.getActivo());

        return dto;
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public java.util.List<ProductoDTO> listarProducto() {
        var entidades = productoRepository.findAll();
        var lista = conImagenes(entidades);
        for (int i = 0; i < lista.size(); i++) {
            lista.get(i).setRevision(entidades.get(i).getRevision());
        }
        return lista;
    }

    @Transactional(readOnly = true)
    public List<ProductoDTO> listarProductosActivos() {
        return conImagenes(productoRepository.findAllByActivoTrue());
    }

    private List<ProductoDTO> conImagenes(List<Producto> entidades) {
        var productos = entidades.stream().map(this::convertirADTO).toList();
        if (productos.isEmpty()) return productos;
        var ids = productos.stream().map(ProductoDTO::getIdProducto).filter(java.util.Objects::nonNull).toList();
        var imagenes = new java.util.HashMap<Integer, List<String>>();
        if (!ids.isEmpty()) {
            for (var imagen : imagenProductoRepository.findByProducto_IdProductoInOrderByImagenPrincipalDescIdImagenAsc(ids)) {
                if (imagen.getProducto() != null && imagen.getProducto().getIdProducto() != null && imagen.getUrlImagen() != null) {
                    imagenes.computeIfAbsent(imagen.getProducto().getIdProducto(), id -> new java.util.ArrayList<>())
                            .add(imagen.getUrlImagen());
                }
            }
        }
        productos.forEach(producto -> producto.setImagenes(imagenes.getOrDefault(producto.getIdProducto(), List.of())));
        return productos;
    }

    @Transactional(readOnly = true)
    public Optional<ProductoDTO> obtenerProductoActivoPorId(Integer idProducto) {
        return productoRepository.findByIdProductoAndActivoTrue(idProducto).map(producto -> {
            var dto = convertirADTO(producto);
            dto.setImagenes(imagenProductoRepository.findByProducto_IdProductoOrderByImagenPrincipalDescIdImagenAsc(idProducto)
                    .stream().map(com.shoparmas.gta.model.ImagenProducto::getUrlImagen).toList());
            return dto;
        });
    }

    @Transactional(readOnly = true)
    public ProductoDTO obtenerProductoPorId(Integer idProducto) {
        Producto producto = buscarProducto(idProducto);
        var dto = convertirADTO(producto);
        dto.setImagenes(imagenProductoRepository.findByProducto_IdProductoOrderByImagenPrincipalDescIdImagenAsc(idProducto)
                .stream().map(com.shoparmas.gta.model.ImagenProducto::getUrlImagen).toList());
        dto.setRevision(producto.getRevision());
        return dto;
    }

    @Transactional
    public ProductoDTO crearProducto(ProductoDTO productoDTO) {
        try {
            Producto producto = new Producto();
            asignarRelaciones(producto, productoDTO);
            producto.setNombreProducto(productoDTO.getNombreProducto());
            producto.setSlug(productoDTO.getSlug());
            producto.setDescripcion(productoDTO.getDescripcion());
            producto.setPrecio(productoDTO.getPrecio());
            producto.setPuntosRp(productoDTO.getPuntosRp());
            producto.setStock(productoDTO.getStock());
            producto.setDano(productoDTO.getDano());
            producto.setPrecisionArma(productoDTO.getPrecisionArma());
            producto.setAlcance(productoDTO.getAlcance());
            producto.setEsDrop(productoDTO.getEsDrop());
            producto.setFechaRegistro(productoDTO.getFechaRegistro());
            producto.setActivo(productoDTO.getActivo());

            Producto guardado = productoRepository.save(producto);
            var dto = convertirADTO(guardado);
            dto.setRevision(productoRepository.consultarRevision(guardado.getIdProducto()));
            return dto;
        } catch (RuntimeException e) {
            throw e;
        }
    }

    @Transactional
    public ProductoDTO actualizarProducto(Integer idProducto, ProductoDTO productoDTO) {
        // La comparación y la escritura se ejecutan en una única sentencia PostgreSQL.
        // La transacción conserva la reserva hasta que JPA valida y guarda la edición.
        var revision = productoDTO.getRevision();
        if (revision != null && productoRepository.reservarRevision(idProducto, revision) == 0) {
            throw conflictoRevision();
        }
        Producto producto = buscarProducto(idProducto);
        asignarRelaciones(producto, productoDTO);
        producto.setNombreProducto(productoDTO.getNombreProducto());
        producto.setSlug(productoDTO.getSlug());
        producto.setDescripcion(productoDTO.getDescripcion());
        producto.setPrecio(productoDTO.getPrecio());
        producto.setPuntosRp(productoDTO.getPuntosRp());
        producto.setStock(productoDTO.getStock());
        producto.setDano(productoDTO.getDano());
        producto.setPrecisionArma(productoDTO.getPrecisionArma());
        producto.setAlcance(productoDTO.getAlcance());
        producto.setEsDrop(productoDTO.getEsDrop());
        producto.setFechaRegistro(productoDTO.getFechaRegistro());
        if (productoDTO.getActivo() != null) producto.setActivo(productoDTO.getActivo());

        Producto actualizado = productoRepository.save(producto);
        productoRepository.flush();
        var dto = convertirADTO(actualizado);
        dto.setRevision(productoRepository.consultarRevision(idProducto));
        return dto;
    }

    @Transactional
    public void cambiarPublicacion(Integer idProducto, Boolean activo, String revision) {
        if (activo == null || revision == null || revision.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Se requieren activo y revisión");
        }
        if (productoRepository.cambiarPublicacion(idProducto, activo, revision) == 0) {
            throw conflictoRevision();
        }
    }

    private ResponseStatusException conflictoRevision() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "El producto cambió o ya no existe");
    }

    private void asignarRelaciones(Producto producto, ProductoDTO dto) {
        Integer idEstadoArma = dto.getIdEstadoArma();
        Integer idSubcategoria = dto.getIdSubcategoria();
        if (idEstadoArma == null || idEstadoArma <= 0 || idSubcategoria == null || idSubcategoria <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "idEstadoArma e idSubcategoria deben ser positivos");
        }

        var estadoArma = estadoArmaRepository.findById(idEstadoArma)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Estado de arma no encontrado"));
        var subcategoria = subcategoriaRepository.findById(idSubcategoria)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subcategoría no encontrada"));
        producto.setEstadoArma(estadoArma);
        producto.setSubcategoria(subcategoria);
    }

    public void eliminarProducto(Integer idProducto) {
        Producto producto = buscarProducto(idProducto);
        productoRepository.delete(producto);
    }
}
