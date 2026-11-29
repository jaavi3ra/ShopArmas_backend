package com.shoparmas.gta.DTO;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class CompraDTO {
    private CompraDTO() {}

    public record Linea(@NotNull @Positive Integer idProducto, @NotNull @Positive Integer cantidad) {}

    public record Pedido(@Positive Integer idDireccion, @NotNull @Positive Integer idMetodoEnvio,
            @NotEmpty @Size(max = 100) List<@NotNull @Valid Linea> productos,
            UUID claveIdempotencia, @Pattern(regexp = "[a-f0-9]{64}") String revisionPrecio) {}

    public record Envio(Integer idMetodoEnvio, String nombre, BigDecimal costo, boolean requiereDireccion) {}

    public record Entrega(Integer idDireccion, String calle, String numero, String departamento,
            String comuna, String codigoPostal, String referencia) {}

    public record Detalle(Integer idProducto, String nombre, int cantidad, BigDecimal precioUnitario,
            BigDecimal subtotal) {}

    public record Cotizacion(List<Detalle> productos, BigDecimal subtotal, BigDecimal total,
            Entrega direccion, Envio envio, String revisionPrecio) {}

    public record Confirmacion(Integer idVenta, String estado, LocalDateTime fecha, Cotizacion compra) {}
}
