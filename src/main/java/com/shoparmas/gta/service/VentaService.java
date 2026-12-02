package com.shoparmas.gta.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import com.shoparmas.gta.DTO.VentaDTO;
import com.shoparmas.gta.dto.DetalleVentaItemDTO;
import com.shoparmas.gta.dto.VentaDetalleDTO;
import com.shoparmas.gta.dto.VentaHistorialDTO;
import com.shoparmas.gta.repository.DetalleVentaRepository;
import com.shoparmas.gta.repository.ImagenProductoRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.shoparmas.gta.model.Venta;
import com.shoparmas.gta.repository.VentaRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class VentaService {
    @Autowired 
    private VentaRepository ventaRepository;
    @Autowired 
    private UsuarioService usuarioService;
    @Autowired 
    private DireccionService direccionService;
    @Autowired 
    private EstadoVentaService estadoVentaService;
    @Autowired 
    private MetodoEnvioService metodoEnvioService;

    @Autowired
    private DetalleVentaRepository detalleVentaRepository;
    @Autowired
    private ImagenProductoRepository imagenProductoRepository;

    @Transactional(readOnly = true)
    public List<VentaHistorialDTO> listarMisVentas(Integer idUsuario) {
        return ventaRepository.listarHistorialPorUsuario(idUsuario);
    }

    @Transactional(readOnly = true)
    public VentaDetalleDTO obtenerDetalleMiVenta(Integer idUsuario, Integer idVenta) {
        var venta = buscarVentaDelUsuario(idVenta, idUsuario);
        var detalles = detalleVentaRepository
                .findByVenta_IdVentaAndVenta_Usuario_IdUsuarioOrderByIdDetalleVentaAsc(idVenta, idUsuario);
        var idsProducto = detalles.stream().map(detalle -> detalle.getProducto().getIdProducto()).distinct().toList();
        Map<Integer, String> urls = new HashMap<>();
        if (!idsProducto.isEmpty()) {
            for (var imagen : imagenProductoRepository
                    .findByProducto_IdProductoInOrderByImagenPrincipalDescIdImagenAsc(idsProducto)) {
                if (Boolean.TRUE.equals(imagen.getImagenPrincipal())) {
                    urls.putIfAbsent(imagen.getProducto().getIdProducto(), imagen.getUrlImagen());
                }
            }
        }

        var items = detalles.stream().map(detalle -> {
            var producto = detalle.getProducto();
            return new DetalleVentaItemDTO(producto.getIdProducto(), producto.getNombreProducto(),
                    detalle.getCantidad(), detalle.getPrecioUnitario(), detalle.getSubtotal(),
                    urls.get(producto.getIdProducto()));
        }).toList();
        var direccion = venta.getDireccion();
        var entrega = direccion == null ? null : new VentaDetalleDTO.DireccionEntrega(direccion.getIdDireccion(),
                direccion.getCalle(), direccion.getNumero(), direccion.getDepartamento(),
                direccion.getComuna().getNombreComuna(), direccion.getCodigoPostal(), direccion.getReferencia());
        var metodo = venta.getMetodoEnvio();
        return new VentaDetalleDTO(venta.getIdVenta(), venta.getFechaVenta(), venta.getSubtotal(),
                venta.getCostoEnvio(), venta.getTotal(), venta.getEstadoVenta().getNombreEstado(),
                items.stream().mapToLong(DetalleVentaItemDTO::cantidad).sum(),
                items, entrega, new VentaDetalleDTO.Envio(metodo.getIdMetodoEnvio(), metodo.getNombreMetodo()));
    }

    private Venta buscarVentaDelUsuario(Integer idVenta, Integer idUsuario) {
        return ventaRepository.findByIdVentaAndUsuario_IdUsuario(idVenta, idUsuario)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venta no encontrada"));
    }

    private Venta buscarVenta(Integer idVenta) {
        log.info("Buscando venta con ID: {}", idVenta);
        return ventaRepository.findById(idVenta)
                .orElseThrow(() -> new RuntimeException("Venta no encontrada con ID: " + idVenta));
    }

    private VentaDTO convertirADTO(Venta venta) {
        VentaDTO dto = new VentaDTO();

        dto.setIdVenta(venta.getIdVenta());
        dto.setIdUsuario(venta.getUsuario().getIdUsuario());
        dto.setIdDireccion(venta.getDireccion() == null ? null : venta.getDireccion().getIdDireccion());
        dto.setIdEstadoVenta(venta.getEstadoVenta().getIdEstadoVenta());
        dto.setIdMetodoEnvio(venta.getMetodoEnvio().getIdMetodoEnvio());
        dto.setFechaVenta(venta.getFechaVenta());
        dto.setSubtotal(venta.getSubtotal());
        dto.setCostoEnvio(venta.getCostoEnvio());
        dto.setTotal(venta.getTotal());

        return dto;
    }

    @Transactional(readOnly = true)
    public VentaDTO obtenerVentaPorId(Integer idVenta, Integer idUsuario) {
        return convertirADTO(buscarVentaDelUsuario(idVenta, idUsuario));
    }

    public VentaDTO crearVenta(VentaDTO ventaDTO) {
        try {
            log.info("Creando venta para el usuario con ID: {}", ventaDTO.getIdUsuario());
            Venta venta = new Venta();

            venta.setUsuario(usuarioService.buscarUsuario(ventaDTO.getIdUsuario()));
            venta.setDireccion(direccionService.buscarDireccion(ventaDTO.getIdDireccion()));
            venta.setEstadoVenta(estadoVentaService.buscarEstadoVenta(ventaDTO.getIdEstadoVenta()));
            venta.setMetodoEnvio(metodoEnvioService.buscarMetodoEnvio(ventaDTO.getIdMetodoEnvio()));
            venta.setFechaVenta(ventaDTO.getFechaVenta());
            venta.setSubtotal(ventaDTO.getSubtotal());
            venta.setCostoEnvio(ventaDTO.getCostoEnvio());
            venta.setTotal(ventaDTO.getTotal());

            Venta guardada = ventaRepository.save(venta);
            log.info("Venta creada con ID: {}", guardada.getIdVenta());
            return convertirADTO(guardada);
        } catch (RuntimeException e) {
            log.error("Error al crear la venta: {}", ventaDTO.getIdUsuario(), e);
            throw e;
        }
    }

    public VentaDTO actualizarVenta(Integer idVenta, VentaDTO ventaDTO) {
        log.info("Actualizando venta con ID: {}", idVenta);
        Venta venta = buscarVenta(idVenta);

        venta.setUsuario(usuarioService.buscarUsuario(ventaDTO.getIdUsuario()));
        venta.setDireccion(direccionService.buscarDireccion(ventaDTO.getIdDireccion()));
        venta.setEstadoVenta(estadoVentaService.buscarEstadoVenta(ventaDTO.getIdEstadoVenta()));
        venta.setMetodoEnvio(metodoEnvioService.buscarMetodoEnvio(ventaDTO.getIdMetodoEnvio()));
        venta.setFechaVenta(ventaDTO.getFechaVenta());
        venta.setSubtotal(ventaDTO.getSubtotal());
        venta.setCostoEnvio(ventaDTO.getCostoEnvio());
        venta.setTotal(ventaDTO.getTotal());

        Venta actualizada = ventaRepository.save(venta);
        log.info("Venta actualizada con ID: {}", actualizada.getIdVenta());
        return convertirADTO(actualizada);
    }

    public void eliminarVenta(Integer idVenta) {
        log.info("Eliminando venta con ID: {}", idVenta);
        Venta venta = buscarVenta(idVenta);
        ventaRepository.delete(venta);
        log.info("Venta eliminada con ID: {}", idVenta);
    }
}
