package com.shoparmas.gta.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record VentaDetalleDTO(Integer idVenta, LocalDateTime fechaVenta, BigDecimal subtotal,
        BigDecimal costoEnvio, BigDecimal total, String estado, long cantidadTotalItems,
        List<DetalleVentaItemDTO> items, DireccionEntrega direccion, Envio envio) {

    public record DireccionEntrega(Integer idDireccion, String calle, String numero, String departamento,
            String comuna, String codigoPostal, String referencia) {}

    public record Envio(Integer idMetodoEnvio, String nombre) {}
}
