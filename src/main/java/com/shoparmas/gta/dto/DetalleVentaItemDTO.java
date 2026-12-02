package com.shoparmas.gta.dto;

import java.math.BigDecimal;

public record DetalleVentaItemDTO(Integer idProducto, String nombreProducto, Integer cantidad,
        BigDecimal precioUnitario, BigDecimal subtotal, String urlImagen) {}
