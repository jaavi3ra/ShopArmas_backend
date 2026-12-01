package com.shoparmas.gta.testservice;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.shoparmas.gta.repository.ProductoRepository;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.shoparmas.gta.DTO.ImagenProductoDTO;
import com.shoparmas.gta.model.ImagenProducto;
import com.shoparmas.gta.model.Producto;
import com.shoparmas.gta.repository.ImagenProductoRepository;
import com.shoparmas.gta.service.ImagenProductoService;

@ExtendWith(MockitoExtension.class)
class ImagenProductoServiceTest {

    @Mock
    private ImagenProductoRepository imagenProductoRepository;

    @Mock
    private ProductoRepository productos;

    @Mock
    private com.shoparmas.gta.service.ArchivosImagenProducto archivos;
    @Mock
    private com.shoparmas.gta.service.ImgBbClient imgBb;

    @Test
    void noSubeCuandoElProductoNoExiste() {
        var archivo = new org.springframework.mock.web.MockMultipartFile("archivo", new byte[] { 1 });
        when(productos.findById(999)).thenReturn(Optional.empty());

        var fallo = assertThrows(ResponseStatusException.class, () -> service.subirArchivo(999, null, false, archivo));

        assertEquals(HttpStatus.NOT_FOUND, fallo.getStatusCode());
        verifyNoInteractions(archivos, imgBb, imagenProductoRepository);
    }

    @Test
    void subirArchivo_DeberiaSubirAImgBbYGuardarUrlImagen() {
        // GIVEN
        byte[] webp = { 'R', 'I', 'F', 'F', 4, 0, 0, 0, 'W', 'E', 'B', 'P' };
        var archivo = new org.springframework.mock.web.MockMultipartFile("archivo", "arma.webp", "image/webp", webp);
        Producto producto = Producto.builder().idProducto(12).build();
        String urlEsperada = "https://i.ibb.co/arma.webp";
        when(productos.findById(12)).thenReturn(Optional.of(producto));
        when(archivos.leerWebp(archivo)).thenReturn(webp);
        when(imgBb.subir(webp)).thenReturn(urlEsperada);
        when(imagenProductoRepository.saveAndFlush(any(ImagenProducto.class))).thenAnswer(llamada -> {
            ImagenProducto entidad = llamada.getArgument(0);
            entidad.setIdImagen(33);
            return entidad;
        });

        // WHEN
        ImagenProductoDTO resultado = service.subirArchivo(12, null, true, archivo);

        // THEN
        var captor = org.mockito.ArgumentCaptor.forClass(ImagenProducto.class);
        verify(imagenProductoRepository).saveAndFlush(captor.capture());
        assertSame(producto, captor.getValue().getProducto());
        assertEquals(urlEsperada, captor.getValue().getUrlImagen());
        assertEquals(true, captor.getValue().getImagenPrincipal());
        assertEquals(33, resultado.getIdImagen());
        assertEquals(12, resultado.getIdProducto());
        assertEquals(urlEsperada, resultado.getUrlImagen());
        assertEquals(true, resultado.getImagenPrincipal());
    }

    @Test
    void registraLaCargaNoConfirmadaSiFallaLaPersistencia() {
        var archivo = new org.springframework.mock.web.MockMultipartFile("archivo", new byte[] { 1 });
        byte[] webp = { 1 };
        String url = "https://i.ibb.co/nueva.webp";
        when(productos.findById(7)).thenReturn(Optional.of(Producto.builder().idProducto(7).build()));
        when(archivos.leerWebp(archivo)).thenReturn(webp);
        when(imgBb.subir(webp)).thenReturn(url);
        when(imagenProductoRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("Prueba"));

        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            assertThrows(DataIntegrityViolationException.class, () -> service.subirArchivo(7, null, false, archivo));
            org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations().forEach(
                    s -> s.afterCompletion(org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK));
            verify(archivos, never()).eliminar(url);
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void publicaLaUrlEnAltasYReemplazos(boolean reemplazo) throws java.io.IOException {
        var archivo = new org.springframework.mock.web.MockMultipartFile("archivo", new byte[] { 1 });
        String url = "https://i.ibb.co/nueva.webp";
        ImagenProducto anterior = entidadExistente();
        Integer idImagen = reemplazo ? anterior.getIdImagen() : null;
        when(productos.findById(21)).thenReturn(Optional.of(anterior.getProducto()));
        if (reemplazo) when(imagenProductoRepository.bloquearPorId(idImagen)).thenReturn(Optional.of(anterior));
        when(archivos.leerWebp(archivo)).thenReturn(archivo.getBytes());
        when(imgBb.subir(archivo.getBytes())).thenReturn(url);
        when(imagenProductoRepository.saveAndFlush(any())).thenAnswer(llamada -> llamada.getArgument(0));

        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            assertEquals(url, service.subirArchivo(21, idImagen, true, archivo).getUrlImagen());
            verify(imgBb).subir(archivo.getBytes());
            verify(imagenProductoRepository).saveAndFlush(org.mockito.ArgumentMatchers.argThat(
                    imagen -> url.equals(imagen.getUrlImagen()) && imagen.getImagenPrincipal()));
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void fallaLaCargaSinModificarReferencias(boolean reemplazo) throws java.io.IOException {
        var archivo = new org.springframework.mock.web.MockMultipartFile("archivo", new byte[] { 1 });
        ImagenProducto anterior = entidadExistente();
        Integer idImagen = reemplazo ? anterior.getIdImagen() : null;
        when(productos.findById(21)).thenReturn(Optional.of(anterior.getProducto()));
        if (reemplazo) when(imagenProductoRepository.bloquearPorId(idImagen)).thenReturn(Optional.of(anterior));
        when(archivos.leerWebp(archivo)).thenReturn(archivo.getBytes());
        when(imgBb.subir(archivo.getBytes())).thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY));

        assertThrows(ResponseStatusException.class, () -> service.subirArchivo(21, idImagen, true, archivo));
        assertEquals("https://example.test/inicial.png", anterior.getUrlImagen());
        verify(imagenProductoRepository, never()).saveAndFlush(any());
    }

    @InjectMocks
    private ImagenProductoService service;

    @Test
    void obtenerImagenProductoPorId_DeberiaMapearEntidad() {
        // GIVEN
        ImagenProducto entity = entidadExistente();
        when(imagenProductoRepository.findById(7)).thenReturn(Optional.of(entity));

        // WHEN
        ImagenProductoDTO resultado = service.obtenerImagenProductoPorId(7);

        // THEN
        assertEquals(7, resultado.getIdImagen());
        assertEquals("https://example.test/inicial.png", resultado.getUrlImagen());
        assertEquals(21, resultado.getIdProducto());
    }

    @Test
    void obtenerImagenProductoPorId_DeberiaFallarSiNoExiste() {
        // GIVEN
        when(imagenProductoRepository.findById(7)).thenReturn(Optional.empty());

        // WHEN
        RuntimeException error = assertThrows(RuntimeException.class, () -> service.obtenerImagenProductoPorId(7));

        // THEN
        assertEquals("Imagen de producto no encontrada con ID: 7", error.getMessage());
    }

    @Test
    void eliminarImagenProducto_DeberiaEliminarEntidadExistente() {
        // GIVEN
        ImagenProducto entity = entidadExistente();
        when(imagenProductoRepository.bloquearPorId(7)).thenReturn(Optional.of(entity));

        // WHEN
        service.eliminarImagenProducto(7);

        // THEN
        verify(imagenProductoRepository).delete(entity);
    }

    @Test
    void crearImagenProducto_DeberiaPropagarErrorDeIntegridad() {
        // GIVEN
        ImagenProductoDTO solicitud = new ImagenProductoDTO();
        solicitud.setUrlImagen("https://example.test/nueva.png");
        Producto producto = entidadExistente().getProducto();
        solicitud.setIdProducto(producto.getIdProducto());
        when(productos.findById(producto.getIdProducto())).thenReturn(Optional.of(producto));
        DataIntegrityViolationException rechazo = new DataIntegrityViolationException("Restricción de integridad");
        when(imagenProductoRepository.save(any(ImagenProducto.class))).thenThrow(rechazo);

        // WHEN
        DataIntegrityViolationException error = assertThrows(DataIntegrityViolationException.class,
                () -> service.crearImagenProducto(solicitud));

        // THEN
        assertSame(rechazo, error);
        verify(imagenProductoRepository).save(any(ImagenProducto.class));
    }

    @Test
    void actualizarImagenProducto_DeberiaGuardarCambios() {
        // GIVEN
        ImagenProducto entity = entidadExistente();
        when(imagenProductoRepository.bloquearPorId(7)).thenReturn(Optional.of(entity));
        ImagenProductoDTO solicitud = new ImagenProductoDTO();
        solicitud.setUrlImagen("https://example.test/nueva.png");
        Producto anterior = entity.getProducto();
        when(imagenProductoRepository.save(entity)).thenAnswer(llamada -> {
            ImagenProducto imagen = llamada.getArgument(0);
            assertSame(anterior, imagen.getProducto());
            return imagen;
        });

        // WHEN
        ImagenProductoDTO resultado = service.actualizarImagenProducto(7, solicitud);

        // THEN
        verify(imagenProductoRepository).save(entity);
        assertEquals(7, resultado.getIdImagen());
        assertEquals("https://example.test/nueva.png", resultado.getUrlImagen());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void guardaProductoResueltoAlCrearOEditar(boolean editar) {
        Producto producto = new Producto();
        producto.setIdProducto(42);
        ImagenProductoDTO solicitud = new ImagenProductoDTO();
        solicitud.setIdProducto(42);
        when(productos.findById(42)).thenReturn(Optional.of(producto));
        if (editar) {
            when(imagenProductoRepository.bloquearPorId(7)).thenReturn(Optional.of(entidadExistente()));
        }
        when(imagenProductoRepository.save(any(ImagenProducto.class))).thenAnswer(llamada -> {
            ImagenProducto imagen = llamada.getArgument(0);
            assertSame(producto, imagen.getProducto());
            return imagen;
        });

        var respuesta = editar ? service.actualizarImagenProducto(7, solicitud)
                : service.crearImagenProducto(solicitud);

        assertEquals(42, respuesta.getIdProducto());
        verify(imagenProductoRepository).save(any(ImagenProducto.class));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void rechazaProductoAusenteOInvalidoAlCrear(Integer idProducto) {
        ImagenProductoDTO solicitud = new ImagenProductoDTO();
        solicitud.setIdProducto(idProducto);

        var error = assertThrows(ResponseStatusException.class, () -> service.crearImagenProducto(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(imagenProductoRepository, productos);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rechazaProductoInexistenteAlCrearOEditar(boolean editar) {
        ImagenProductoDTO solicitud = new ImagenProductoDTO();
        solicitud.setIdProducto(42);
        if (editar) {
            when(imagenProductoRepository.bloquearPorId(7)).thenReturn(Optional.of(entidadExistente()));
        }

        var error = assertThrows(ResponseStatusException.class, () -> {
            if (editar) {
                service.actualizarImagenProducto(7, solicitud);
            } else {
                service.crearImagenProducto(solicitud);
            }
        });

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(productos).findById(42);
        verify(imagenProductoRepository, never()).save(any(ImagenProducto.class));
    }

    private ImagenProducto entidadExistente() {
        ImagenProducto entity = new ImagenProducto();
        entity.setIdImagen(7);
        entity.setUrlImagen("https://example.test/inicial.png");
        Producto producto = new Producto();
        producto.setIdProducto(21);
        entity.setProducto(producto);
        return entity;
    }
}
