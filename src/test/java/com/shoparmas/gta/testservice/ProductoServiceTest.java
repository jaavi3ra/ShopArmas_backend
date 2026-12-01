package com.shoparmas.gta.testservice;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.shoparmas.gta.repository.EstadoArmaRepository;
import com.shoparmas.gta.repository.ImagenProductoRepository;
import com.shoparmas.gta.repository.SubcategoriaRepository;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.shoparmas.gta.DTO.ProductoDTO;
import com.shoparmas.gta.model.EstadoArma;
import com.shoparmas.gta.model.ImagenProducto;
import com.shoparmas.gta.model.Producto;
import com.shoparmas.gta.model.Subcategoria;
import com.shoparmas.gta.repository.ProductoRepository;
import com.shoparmas.gta.service.ProductoService;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private ImagenProductoRepository imagenProductoRepository;

    @Mock
    private EstadoArmaRepository estados;
    @Mock
    private SubcategoriaRepository subcategorias;

    @InjectMocks
    private ProductoService service;

    @Test
    void obtenerProductoPorId_DeberiaMapearEntidad() {
        // GIVEN
        Producto entity = entidadExistente();
        when(productoRepository.findById(7)).thenReturn(Optional.of(entity));

        // WHEN
        ProductoDTO resultado = service.obtenerProductoPorId(7);

        // THEN
        assertEquals(7, resultado.getIdProducto());
        assertEquals("Producto inicial", resultado.getNombreProducto());
        assertEquals(21, resultado.getIdEstadoArma());
        assertEquals(22, resultado.getIdSubcategoria());
        assertTrue(resultado.getImagenes().isEmpty());
    }

    @Test
    void listarProductosActivos_DeberiaIncluirImagenesAsociadas() {
        // GIVEN
        Producto conImagenes = entidadExistente();
        Producto sinImagenes = entidadExistente();
        sinImagenes.setIdProducto(8);
        sinImagenes.setNombreProducto("Producto sin imagen");

        ImagenProducto imgPrincipal = ImagenProducto.builder()
                .idImagen(10)
                .producto(conImagenes)
                .urlImagen("https://i.ibb.co/principal.webp")
                .imagenPrincipal(true)
                .build();
        ImagenProducto imgSecundaria = ImagenProducto.builder()
                .idImagen(11)
                .producto(conImagenes)
                .urlImagen("https://i.ibb.co/secundaria.webp")
                .imagenPrincipal(false)
                .build();

        when(productoRepository.findAllByActivoTrue()).thenReturn(List.of(conImagenes, sinImagenes));
        when(imagenProductoRepository.findByProducto_IdProductoInOrderByImagenPrincipalDescIdImagenAsc(List.of(7, 8)))
                .thenReturn(List.of(imgPrincipal, imgSecundaria));

        // WHEN
        List<ProductoDTO> catalogo = service.listarProductosActivos();

        // THEN
        assertEquals(2, catalogo.size());
        assertEquals(List.of("https://i.ibb.co/principal.webp", "https://i.ibb.co/secundaria.webp"),
                catalogo.get(0).getImagenes());
        assertTrue(catalogo.get(1).getImagenes().isEmpty());
        verify(imagenProductoRepository).findByProducto_IdProductoInOrderByImagenPrincipalDescIdImagenAsc(List.of(7, 8));
    }

    @Test
    void obtenerProductoActivoPorId_DeberiaIncluirImagenesAsociadas() {
        // GIVEN
        Producto activo = entidadExistente();
        ImagenProducto img = ImagenProducto.builder()
                .idImagen(10)
                .producto(activo)
                .urlImagen("https://i.ibb.co/arma.webp")
                .imagenPrincipal(true)
                .build();
        when(productoRepository.findByIdProductoAndActivoTrue(7)).thenReturn(Optional.of(activo));
        when(imagenProductoRepository.findByProducto_IdProductoOrderByImagenPrincipalDescIdImagenAsc(7))
                .thenReturn(List.of(img));

        // WHEN
        Optional<ProductoDTO> resultado = service.obtenerProductoActivoPorId(7);

        // THEN
        assertTrue(resultado.isPresent());
        assertEquals(List.of("https://i.ibb.co/arma.webp"), resultado.get().getImagenes());
        verify(imagenProductoRepository).findByProducto_IdProductoOrderByImagenPrincipalDescIdImagenAsc(7);
    }

    @Test
    void obtenerProductoPorId_DeberiaFallarSiNoExiste() {
        // GIVEN
        when(productoRepository.findById(7)).thenReturn(Optional.empty());

        // WHEN
        RuntimeException error = assertThrows(RuntimeException.class, () -> service.obtenerProductoPorId(7));

        // THEN
        assertEquals("Producto no encontrado con ID: 7", error.getMessage());
    }

    @Test
    void eliminarProducto_DeberiaEliminarEntidadExistente() {
        // GIVEN
        Producto entity = entidadExistente();
        when(productoRepository.findById(7)).thenReturn(Optional.of(entity));

        // WHEN
        service.eliminarProducto(7);

        // THEN
        verify(productoRepository).delete(entity);
    }

    @Test
    void crearProducto_DeberiaPropagarErrorDeIntegridad() {
        // GIVEN
        ProductoDTO solicitud = new ProductoDTO();
        solicitud.setNombreProducto("Producto editado");
        prepararReferencias(solicitud, entidadExistente());
        DataIntegrityViolationException rechazo = new DataIntegrityViolationException("Restricción de integridad");
        when(productoRepository.save(any(Producto.class))).thenThrow(rechazo);

        // WHEN
        DataIntegrityViolationException error = assertThrows(DataIntegrityViolationException.class,
                () -> service.crearProducto(solicitud));

        // THEN
        assertSame(rechazo, error);
        verify(productoRepository).save(any(Producto.class));
    }

    @Test
    void actualizarProducto_DeberiaFallarAntesDeGuardarSiNoExiste() {
        // GIVEN
        when(productoRepository.findById(7)).thenReturn(Optional.empty());

        // WHEN
        RuntimeException error = assertThrows(RuntimeException.class,
                () -> service.actualizarProducto(7, new ProductoDTO()));

        // THEN
        assertEquals("Producto no encontrado con ID: 7", error.getMessage());
        verify(productoRepository).findById(7);
        verifyNoMoreInteractions(productoRepository);
    }

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void guardaLasRelacionesResueltasEnCreacionYEdicion(boolean editar) {
        Producto referencias = entidadExistente();
        ProductoDTO solicitud = new ProductoDTO();
        prepararReferencias(solicitud, referencias);
        if (editar) {
            when(productoRepository.findById(7)).thenReturn(Optional.of(new Producto()));
        }
        when(productoRepository.save(any(Producto.class))).thenAnswer(llamada -> {
            Producto producto = llamada.getArgument(0);
            assertSame(referencias.getEstadoArma(), producto.getEstadoArma());
            assertSame(referencias.getSubcategoria(), producto.getSubcategoria());
            return producto;
        });

        ProductoDTO respuesta = editar ? service.actualizarProducto(7, solicitud) : service.crearProducto(solicitud);

        assertEquals(21, respuesta.getIdEstadoArma());
        assertEquals(22, respuesta.getIdSubcategoria());
        verify(productoRepository).save(any(Producto.class));
    }

    @ParameterizedTest
    @CsvSource(value = {"null,22", "21,null", "0,22", "21,-1"}, nullValues = "null")
    void rechazaIdentificadoresAusentesOInvalidos(Integer estado, Integer subcategoria) {
        ProductoDTO solicitud = new ProductoDTO();
        solicitud.setIdEstadoArma(estado);
        solicitud.setIdSubcategoria(subcategoria);

        var error = assertThrows(ResponseStatusException.class, () -> service.crearProducto(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(estados, subcategorias, productoRepository);
    }

    @ParameterizedTest
    @CsvSource({"true", "false"})
    void rechazaReferenciasInexistentesAntesDeGuardar(boolean existeEstado) {
        Producto referencias = entidadExistente();
        ProductoDTO solicitud = new ProductoDTO();
        solicitud.setIdEstadoArma(21);
        solicitud.setIdSubcategoria(22);
        if (existeEstado) {
            when(estados.findById(21)).thenReturn(Optional.of(referencias.getEstadoArma()));
        }
        var error = assertThrows(ResponseStatusException.class, () -> service.crearProducto(solicitud));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(productoRepository, never()).save(any(Producto.class));
    }

    private void prepararReferencias(ProductoDTO solicitud, Producto referencias) {
        solicitud.setIdEstadoArma(21);
        solicitud.setIdSubcategoria(22);
        when(estados.findById(21)).thenReturn(Optional.of(referencias.getEstadoArma()));
        when(subcategorias.findById(22)).thenReturn(Optional.of(referencias.getSubcategoria()));
    }

    private Producto entidadExistente() {
        Producto entity = new Producto();
        entity.setIdProducto(7);
        entity.setNombreProducto("Producto inicial");
        EstadoArma estadoArma = new EstadoArma();
        estadoArma.setIdEstadoArma(21);
        entity.setEstadoArma(estadoArma);
        Subcategoria subcategoria = new Subcategoria();
        subcategoria.setIdSubcategoria(22);
        entity.setSubcategoria(subcategoria);
        return entity;
    }
}
