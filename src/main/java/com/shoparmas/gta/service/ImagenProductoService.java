package com.shoparmas.gta.service;

import com.shoparmas.gta.model.Producto;
import com.shoparmas.gta.repository.ProductoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.shoparmas.gta.DTO.ImagenProductoDTO;
import com.shoparmas.gta.model.ImagenProducto;
import com.shoparmas.gta.repository.ImagenProductoRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ImagenProductoService {
    @Autowired 
    private ImagenProductoRepository imagenProductoRepository;
    @Autowired
    private ProductoRepository productoRepository;
    @Autowired
    private ArchivosImagenProducto archivos;
    @Autowired
    private ImgBbClient imgBb;

    private ImagenProducto buscarImagenProducto(Integer idImagen) {
        log.info("Buscando imagen de producto con ID: {}", idImagen);
        return imagenProductoRepository.findById(idImagen)
                .orElseThrow(() -> new RuntimeException("Imagen de producto no encontrada con ID: " + idImagen));
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public java.util.List<ImagenProductoDTO> listarImagenProducto(Integer idProducto) {
        return imagenProductoRepository.findByProducto_IdProductoOrderByImagenPrincipalDescIdImagenAsc(idProducto).stream()
                .map(this::convertirADTO)
                .toList();
    }

    private ImagenProductoDTO convertirADTO(ImagenProducto imagenProducto) {
        ImagenProductoDTO dto = new ImagenProductoDTO();

        dto.setIdImagen(imagenProducto.getIdImagen());
        dto.setIdProducto(imagenProducto.getProducto().getIdProducto());
        dto.setUrlImagen(imagenProducto.getUrlImagen());
        dto.setImagenPrincipal(imagenProducto.getImagenPrincipal());
        dto.setFechaRegistro(imagenProducto.getFechaRegistro());

        return dto;
    }

    public ImagenProductoDTO obtenerImagenProductoPorId(Integer idImagen) {
        ImagenProducto imagenProducto = buscarImagenProducto(idImagen);
        return convertirADTO(imagenProducto);
    }

    @Transactional
    public ImagenProductoDTO crearImagenProducto(ImagenProductoDTO imagenProductoDTO) {
        validarReferencia(imagenProductoDTO.getUrlImagen(), null);
        try {
            log.info("Creando imagen de producto para el producto con ID: {}", imagenProductoDTO.getIdProducto());
            ImagenProducto imagenProducto = new ImagenProducto();
            imagenProducto.setProducto(resolverProducto(imagenProductoDTO.getIdProducto()));
            imagenProducto.setUrlImagen(imagenProductoDTO.getUrlImagen());
            imagenProducto.setImagenPrincipal(imagenProductoDTO.getImagenPrincipal());
            imagenProducto.setFechaRegistro(imagenProductoDTO.getFechaRegistro());

            ImagenProducto guardada = imagenProductoRepository.save(imagenProducto);
            return convertirADTO(guardada);
        } catch (RuntimeException e) {
            log.error("Error al crear la imagen de producto para el producto con ID: {}", imagenProductoDTO.getIdProducto(), e);
            throw e;
        }
    }

    @Transactional
    public ImagenProductoDTO actualizarImagenProducto(Integer idImagen, ImagenProductoDTO imagenProductoDTO) {
        log.info("Actualizando imagen de producto con ID: {}", idImagen);
        ImagenProducto imagenProducto = bloquearImagen(idImagen);
        if (imagenProductoDTO.getIdProducto() != null) {
            imagenProducto.setProducto(resolverProducto(imagenProductoDTO.getIdProducto()));
        }
        String anterior = imagenProducto.getUrlImagen();
        validarReferencia(imagenProductoDTO.getUrlImagen(), anterior);
        if (!java.util.Objects.equals(anterior, imagenProductoDTO.getUrlImagen())) limpiarAlConfirmar(anterior);
        imagenProducto.setUrlImagen(imagenProductoDTO.getUrlImagen());
        imagenProducto.setImagenPrincipal(imagenProductoDTO.getImagenPrincipal());
        imagenProducto.setFechaRegistro(imagenProductoDTO.getFechaRegistro());

        ImagenProducto guardada = imagenProductoRepository.save(imagenProducto);
        return convertirADTO(guardada);
    }

    private Producto resolverProducto(Integer idProducto) {
        if (idProducto == null || idProducto <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "idProducto debe ser positivo");
        }
        return productoRepository.findById(idProducto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto no encontrado"));
    }

    @Transactional
    public ImagenProductoDTO subirArchivo(Integer idProducto, Integer idImagen, boolean principal,
            org.springframework.web.multipart.MultipartFile archivo) {
        Producto producto = resolverProducto(idProducto);
        ImagenProducto imagen = idImagen == null ? new ImagenProducto() : bloquearImagen(idImagen);
        if (idImagen != null && !idProducto.equals(imagen.getProducto().getIdProducto())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Imagen del producto no encontrada");
        }
        byte[] webp = archivos.leerWebp(archivo);
        String anterior = imagen.getUrlImagen();
        String url = imgBb.subir(webp);
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int status) {
                            if (status == STATUS_COMMITTED) archivos.eliminar(anterior);
                            else log.warn("Carga ImgBB sin confirmación en PostgreSQL para producto {} e imagen {}. Puede quedar un archivo remoto huérfano",
                                    idProducto, idImagen);
                        }
                    });
        }
        imagen.setProducto(producto);
        imagen.setImagenPrincipal(principal);
        imagen.setUrlImagen(url);
        return convertirADTO(imagenProductoRepository.saveAndFlush(imagen));
    }

    public org.springframework.core.io.Resource obtenerArchivo(String nombre) {
        if (!imagenProductoRepository.existsByUrlImagen(ArchivosImagenProducto.PREFIJO + nombre)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        var recurso = archivos.abrir(nombre);
        if (recurso == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return recurso;
    }

    private ImagenProducto bloquearImagen(Integer id) {
        return imagenProductoRepository.bloquearPorId(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Imagen no encontrada"));
    }

    private void validarReferencia(String url, String anterior) {
        if (url != null && url.startsWith(ArchivosImagenProducto.PREFIJO) && !url.equals(anterior)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Usa la carga de archivos para asociar un BMP");
        }
    }

    private void limpiarAlConfirmar(String anterior) {
        if (anterior == null || !anterior.startsWith(ArchivosImagenProducto.PREFIJO)) return;
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        archivos.eliminar(anterior);
                    }
                });
    }

    @Transactional
    public void eliminarImagenProducto(Integer idImagen) {
        log.info("Eliminando imagen de producto con ID: {}", idImagen);
        ImagenProducto imagenProducto = bloquearImagen(idImagen);
        imagenProductoRepository.delete(imagenProducto);
        limpiarAlConfirmar(imagenProducto.getUrlImagen());
    }
}
