package com.shoparmas.gta.DTO;

import java.math.BigDecimal;

public record PerfilRespuesta(
        Integer idUsuario, String nombreUsuario, String correo,
        String rol, BigDecimal saldo, Integer puntosRp) {
}
