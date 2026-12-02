package com.shoparmas.gta.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.hateoas.server.core.Relation;

@Relation(itemRelation = "venta", collectionRelation = "ventas")
public record VentaHistorialDTO(Integer idVenta, LocalDateTime fechaVenta, BigDecimal subtotal,
        BigDecimal costoEnvio, BigDecimal total, String estado, Long cantidadTotalItems) {}
