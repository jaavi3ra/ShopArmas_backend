package com.shoparmas.gta.testservice;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.shoparmas.gta.DTO.VentaDTO;
import com.shoparmas.gta.dto.VentaHistorialDTO;
import com.shoparmas.gta.model.Comuna;
import com.shoparmas.gta.model.DetalleVenta;
import com.shoparmas.gta.model.Direccion;
import com.shoparmas.gta.model.ImagenProducto;
import com.shoparmas.gta.model.Producto;
import com.shoparmas.gta.model.EstadoVenta;
import com.shoparmas.gta.model.MetodoEnvio;
import com.shoparmas.gta.model.Usuario;
import com.shoparmas.gta.model.Venta;
import com.shoparmas.gta.repository.DetalleVentaRepository;
import com.shoparmas.gta.repository.ImagenProductoRepository;
import com.shoparmas.gta.repository.VentaRepository;
import com.shoparmas.gta.service.DireccionService;
import com.shoparmas.gta.service.EstadoVentaService;
import com.shoparmas.gta.service.MetodoEnvioService;
import com.shoparmas.gta.service.UsuarioService;
import com.shoparmas.gta.service.VentaService;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    @Mock
    private VentaRepository ventaRepository;

    @Mock
    private UsuarioService usuarioService;

    @Mock
    private DireccionService direccionService;

    @Mock
    private EstadoVentaService estadoVentaService;

    @Mock
    private MetodoEnvioService metodoEnvioService;

    @Mock
    private DetalleVentaRepository detalleVentaRepository;

    @Mock
    private ImagenProductoRepository imagenProductoRepository;

    @InjectMocks
    private VentaService service;

    @Test
    void obtenerVentaPorId_DeberiaMapearEntidad() {
        // GIVEN
        Venta entity = entidadExistente();
        when(ventaRepository.findByIdVentaAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(entity));

        // WHEN
        VentaDTO resultado = service.obtenerVentaPorId(7, 21);

        // THEN
        assertEquals(7, resultado.getIdVenta());
        assertEquals(new BigDecimal("150.00"), resultado.getTotal());
        assertEquals(21, resultado.getIdUsuario());
        assertEquals(22, resultado.getIdDireccion());
        assertEquals(23, resultado.getIdEstadoVenta());
        assertEquals(24, resultado.getIdMetodoEnvio());
    }

    @Test
    void obtenerVentaPorId_DeberiaFallarSiNoExiste() {
        // GIVEN
        when(ventaRepository.findByIdVentaAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.empty());

        // WHEN
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.obtenerVentaPorId(7, 21));

        // THEN
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void eliminarVenta_DeberiaEliminarEntidadExistente() {
        // GIVEN
        Venta entity = entidadExistente();
        when(ventaRepository.findById(7)).thenReturn(Optional.of(entity));

        // WHEN
        service.eliminarVenta(7);

        // THEN
        verify(ventaRepository).delete(entity);
    }

    @Test
    void crearVenta_DeberiaGuardarDatosDeLaSolicitud() {
        // GIVEN
        VentaDTO solicitud = new VentaDTO();
        solicitud.setTotal(new BigDecimal("250.00"));
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(31);
        solicitud.setIdUsuario(31);
        when(usuarioService.buscarUsuario(31)).thenReturn(usuario);
        Direccion direccion = new Direccion();
        direccion.setIdDireccion(32);
        solicitud.setIdDireccion(32);
        when(direccionService.buscarDireccion(32)).thenReturn(direccion);
        EstadoVenta estadoVenta = new EstadoVenta();
        estadoVenta.setIdEstadoVenta(33);
        solicitud.setIdEstadoVenta(33);
        when(estadoVentaService.buscarEstadoVenta(33)).thenReturn(estadoVenta);
        MetodoEnvio metodoEnvio = new MetodoEnvio();
        metodoEnvio.setIdMetodoEnvio(34);
        solicitud.setIdMetodoEnvio(34);
        when(metodoEnvioService.buscarMetodoEnvio(34)).thenReturn(metodoEnvio);
        when(ventaRepository.save(any(Venta.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // WHEN
        VentaDTO resultado = service.crearVenta(solicitud);

        // THEN
        ArgumentCaptor<Venta> captor = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(captor.capture());
        assertEquals(new BigDecimal("250.00"), captor.getValue().getTotal());
        assertEquals(new BigDecimal("250.00"), resultado.getTotal());
        assertEquals(31, resultado.getIdUsuario());
        assertEquals(32, resultado.getIdDireccion());
        assertEquals(33, resultado.getIdEstadoVenta());
        assertEquals(34, resultado.getIdMetodoEnvio());
    }

    @Test
    void actualizarVenta_DeberiaGuardarCambios() {
        // GIVEN
        Venta entity = entidadExistente();
        when(ventaRepository.findById(7)).thenReturn(Optional.of(entity));
        VentaDTO solicitud = new VentaDTO();
        solicitud.setTotal(new BigDecimal("250.00"));
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(31);
        solicitud.setIdUsuario(31);
        when(usuarioService.buscarUsuario(31)).thenReturn(usuario);
        Direccion direccion = new Direccion();
        direccion.setIdDireccion(32);
        solicitud.setIdDireccion(32);
        when(direccionService.buscarDireccion(32)).thenReturn(direccion);
        EstadoVenta estadoVenta = new EstadoVenta();
        estadoVenta.setIdEstadoVenta(33);
        solicitud.setIdEstadoVenta(33);
        when(estadoVentaService.buscarEstadoVenta(33)).thenReturn(estadoVenta);
        MetodoEnvio metodoEnvio = new MetodoEnvio();
        metodoEnvio.setIdMetodoEnvio(34);
        solicitud.setIdMetodoEnvio(34);
        when(metodoEnvioService.buscarMetodoEnvio(34)).thenReturn(metodoEnvio);
        when(ventaRepository.save(entity)).thenReturn(entity);

        // WHEN
        VentaDTO resultado = service.actualizarVenta(7, solicitud);

        // THEN
        verify(ventaRepository).save(entity);
        assertEquals(7, resultado.getIdVenta());
        assertEquals(new BigDecimal("250.00"), resultado.getTotal());
        assertEquals(31, resultado.getIdUsuario());
        assertEquals(32, resultado.getIdDireccion());
        assertEquals(33, resultado.getIdEstadoVenta());
        assertEquals(34, resultado.getIdMetodoEnvio());
    }

    @Test
    void listarMisVentas_DeberiaConservarResumenEnOrdenDelRepositorio() {
        // GIVEN
        var fecha = LocalDateTime.of(2026, 11, 15, 13, 0);
        var reciente = new VentaHistorialDTO(8, fecha, BigDecimal.TEN, BigDecimal.ZERO,
                BigDecimal.TEN, "Pendiente", 3L);
        var anterior = new VentaHistorialDTO(7, fecha.minusDays(1), BigDecimal.ONE, BigDecimal.ZERO,
                BigDecimal.ONE, "Entregada", 1L);
        when(ventaRepository.listarHistorialPorUsuario(21)).thenReturn(List.of(reciente, anterior));

        // WHEN
        var resultado = service.listarMisVentas(21);

        // THEN
        assertEquals(List.of(reciente, anterior), resultado);
        verify(ventaRepository).listarHistorialPorUsuario(21);
        verifyNoInteractions(detalleVentaRepository, imagenProductoRepository);
    }

    @Test
    void listarMisVentas_DeberiaRetornarListaVacia() {
        // GIVEN
        when(ventaRepository.listarHistorialPorUsuario(21)).thenReturn(List.of());

        // WHEN
        var resultado = service.listarMisVentas(21);

        // THEN
        assertEquals(List.of(), resultado);
    }

    @ParameterizedTest
    @CsvSource({"21, 999", "22, 7"})
    void obtenerDetalleMiVenta_DeberiaOcultarVentasInexistentesOAjenas(Integer idUsuario, Integer idVenta) {
        // GIVEN
        when(ventaRepository.findByIdVentaAndUsuario_IdUsuario(idVenta, idUsuario)).thenReturn(Optional.empty());

        // WHEN
        var error = assertThrows(ResponseStatusException.class,
                () -> service.obtenerDetalleMiVenta(idUsuario, idVenta));

        // THEN
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(detalleVentaRepository, imagenProductoRepository);
    }

    @Test
    void obtenerDetalleMiVenta_DeberiaUsarImportesHistoricosEImagenesPrincipales() {
        // GIVEN
        var venta = entidadExistente();
        venta.getDireccion().setComuna(Comuna.builder().nombreComuna("Santiago").build());
        venta.getMetodoEnvio().setNombreMetodo("Despacho");
        var primero = Producto.builder().idProducto(4).nombreProducto("Primero").precio(BigDecimal.TEN).build();
        var segundo = Producto.builder().idProducto(5).nombreProducto("Segundo").build();
        var linea = DetalleVenta.builder().producto(primero).cantidad(2)
                .precioUnitario(BigDecimal.ONE).subtotal(new BigDecimal("2.00")).build();
        var otraLinea = DetalleVenta.builder().producto(segundo).cantidad(3)
                .precioUnitario(BigDecimal.ONE).subtotal(new BigDecimal("3.00")).build();

        when(ventaRepository.findByIdVentaAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(venta));
        when(detalleVentaRepository
                .findByVenta_IdVentaAndVenta_Usuario_IdUsuarioOrderByIdDetalleVentaAsc(7, 21))
                .thenReturn(List.of(linea, otraLinea));
        when(imagenProductoRepository.findByProducto_IdProductoInOrderByImagenPrincipalDescIdImagenAsc(List.of(4, 5)))
                .thenReturn(List.of(
                        ImagenProducto.builder().producto(primero).imagenPrincipal(true).urlImagen("/principal").build(),
                        ImagenProducto.builder().producto(primero).imagenPrincipal(true).urlImagen("/otra").build(),
                        ImagenProducto.builder().producto(segundo).urlImagen("/secundaria").build()));

        // WHEN
        var resultado = service.obtenerDetalleMiVenta(21, 7);

        // THEN
        assertEquals(5L, resultado.cantidadTotalItems());
        assertEquals(BigDecimal.ONE, resultado.items().getFirst().precioUnitario());
        assertEquals(new BigDecimal("2.00"), resultado.items().getFirst().subtotal());
        assertEquals("/principal", resultado.items().getFirst().urlImagen());
        assertNull(resultado.items().getLast().urlImagen());
        assertEquals("Santiago", resultado.direccion().comuna());
        assertEquals("Despacho", resultado.envio().nombre());
        verify(imagenProductoRepository).findByProducto_IdProductoInOrderByImagenPrincipalDescIdImagenAsc(List.of(4, 5));
    }

    private Venta entidadExistente() {
        Venta entity = new Venta();
        entity.setIdVenta(7);
        entity.setTotal(new BigDecimal("150.00"));
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(21);
        entity.setUsuario(usuario);
        Direccion direccion = new Direccion();
        direccion.setIdDireccion(22);
        entity.setDireccion(direccion);
        EstadoVenta estadoVenta = new EstadoVenta();
        estadoVenta.setIdEstadoVenta(23);
        entity.setEstadoVenta(estadoVenta);
        MetodoEnvio metodoEnvio = new MetodoEnvio();
        metodoEnvio.setIdMetodoEnvio(24);
        entity.setMetodoEnvio(metodoEnvio);
        return entity;
    }
}
