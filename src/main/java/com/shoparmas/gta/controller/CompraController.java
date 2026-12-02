package com.shoparmas.gta.controller;

import com.shoparmas.gta.DTO.CompraDTO.*;
import com.shoparmas.gta.security.UsuarioPrincipal;
import com.shoparmas.gta.service.CompraService;
import jakarta.validation.Valid;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.*;

@RestController
@RequestMapping(value = "/api/v1/compra", produces = MediaTypes.HAL_JSON_VALUE)
public class CompraController {
    private final CompraService servicio;

    public CompraController(CompraService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/metodos-envio")
    public CollectionModel<EntityModel<Envio>> metodos() {
        var items = servicio.metodos().stream().map(EntityModel::of).toList();
        return CollectionModel.of(items, linkTo(methodOn(CompraController.class).metodos()).withSelfRel())
                .withFallbackType(EntityModel.class, Envio.class);
    }

    @PostMapping("/cotizacion")
    public EntityModel<Cotizacion> cotizar(@AuthenticationPrincipal UsuarioPrincipal comprador,
            @Valid @RequestBody Pedido pedido) {
        return EntityModel.of(servicio.cotizar(comprador.perfil().idUsuario(), pedido));
    }

    @PostMapping
    public EntityModel<Confirmacion> confirmar(@AuthenticationPrincipal UsuarioPrincipal comprador,
            @Valid @RequestBody Pedido pedido) {
        var confirmacion = servicio.confirmar(comprador.perfil().idUsuario(), pedido);
        return EntityModel.of(confirmacion,
                linkTo(methodOn(VentaController.class).obtenerVentaPorId(confirmacion.idVenta(), null)).withSelfRel());
    }

    @ExceptionHandler(CompraService.CompraRechazada.class)
    ProblemDetail rechazada(CompraService.CompraRechazada fallo) {
        var problema = ProblemDetail.forStatusAndDetail(fallo.getStatusCode(), fallo.getReason());
        problema.setProperty("codigo", fallo.codigo());
        return problema;
    }
}
